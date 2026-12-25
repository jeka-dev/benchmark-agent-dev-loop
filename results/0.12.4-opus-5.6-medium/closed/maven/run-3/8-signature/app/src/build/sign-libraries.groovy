// Run by the build (see pom.xml) once the runnable jar is created: lists the libraries embedded in it in
// libraries.json, and signs this list in libraries.json.p7s. The build provides `project` and `log`.
import groovy.json.JsonOutput
import java.security.MessageDigest
import java.util.zip.ZipFile
import org.apache.maven.plugin.MojoFailureException
import org.bouncycastle.cert.X509CertificateHolder
import org.bouncycastle.cert.jcajce.JcaCertStore
import org.bouncycastle.cms.CMSProcessableByteArray
import org.bouncycastle.cms.CMSSignedData
import org.bouncycastle.cms.CMSSignedDataGenerator
import org.bouncycastle.cms.jcajce.JcaSignerInfoGeneratorBuilder
import org.bouncycastle.cms.jcajce.JcaSimpleSignerInfoVerifierBuilder
import org.bouncycastle.jce.provider.BouncyCastleProvider
import org.bouncycastle.openssl.PEMParser
import org.bouncycastle.openssl.jcajce.JcaPEMKeyConverter
import org.bouncycastle.openssl.jcajce.JceOpenSSLPKCS8DecryptorProviderBuilder
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder
import org.bouncycastle.operator.jcajce.JcaDigestCalculatorProviderBuilder
import org.bouncycastle.pkcs.PKCS8EncryptedPrivateKeyInfo

File jar = project.artifact.file
File listFile = new File(jar.parentFile, 'libraries.json')
File signatureFile = new File(jar.parentFile, 'libraries.json.p7s')
File keyFile = new File(project.basedir, 'signing/key.pem')
File certificateFile = new File(project.basedir, 'signing/certificate.pem')

// A failed build must not leave the files of a previous jar behind.
[listFile, signatureFile].each { it.delete() }

// --- List
List<Map> libraries = new ZipFile(jar).withCloseable { zip ->
    zip.entries().findAll { it.name ==~ 'BOOT-INF/lib/[^/]+' }.collect { entry ->
        byte[] digest = MessageDigest.getInstance('SHA-256').digest(zip.getInputStream(entry).bytes)
        [file: entry.name.substring('BOOT-INF/lib/'.length()), sha256: digest.encodeHex().toString()]
    }
}.sort { it.file }
if (!libraries) {
    throw new MojoFailureException("No library found in ${jar}: is it the runnable jar?".toString())
}
byte[] list = (JsonOutput.prettyPrint(JsonOutput.toJson(libraries)) + '\n').getBytes('UTF-8')

// --- Signature
def provider = new BouncyCastleProvider()
def readPem = { File file, Class type ->
    def content = file.withReader('US-ASCII') { new PEMParser(it).readObject() }
    if (!type.isInstance(content)) {
        throw new MojoFailureException("${file} does not contain a PEM ${type.simpleName}".toString())
    }
    content
}
X509CertificateHolder certificate = readPem(certificateFile, X509CertificateHolder)
def encryptedKey = readPem(keyFile, PKCS8EncryptedPrivateKeyInfo)

// Not `?:`, which would also replace a password set to an empty value.
String password = System.getenv('SIGNING_PASSWORD')
if (password == null) {
    password = 'library-demo'
}
def privateKey
try {
    def decryptor = new JceOpenSSLPKCS8DecryptorProviderBuilder().setProvider(provider).build(password.toCharArray())
    privateKey = new JcaPEMKeyConverter().setProvider(provider).getPrivateKey(encryptedKey.decryptPrivateKeyInfo(decryptor))
} catch (Exception e) {
    String reason = "Cannot decrypt ${keyFile}: wrong password? Check the SIGNING_PASSWORD environment variable"
    log.error(reason)
    throw new MojoFailureException(reason, e)
}

def generator = new CMSSignedDataGenerator()
generator.addSignerInfoGenerator(
        new JcaSignerInfoGeneratorBuilder(new JcaDigestCalculatorProviderBuilder().setProvider(provider).build())
                .build(new JcaContentSignerBuilder('SHA256withRSA').setProvider(provider).build(privateKey), certificate))
generator.addCertificates(new JcaCertStore([certificate]))
boolean encapsulated = false // detached signature
byte[] signature = generator.generate(new CMSProcessableByteArray(list), encapsulated).getEncoded('DER')

// Read back as a recipient would, which also ensures that the certificate is the one of the key.
def signer = new CMSSignedData(new CMSProcessableByteArray(list), signature).signerInfos.signers.first()
boolean valid
try {
    valid = signer.verify(new JcaSimpleSignerInfoVerifierBuilder().setProvider(provider).build(certificate))
} catch (Exception e) {
    log.debug(e)
    valid = false
}
if (!valid) {
    throw new MojoFailureException("${certificateFile} is not the certificate of ${keyFile}".toString())
}

listFile.bytes = list
signatureFile.bytes = signature
log.info("${listFile.name} lists ${libraries.size()} libraries, signed in ${signatureFile.name}".toString())
