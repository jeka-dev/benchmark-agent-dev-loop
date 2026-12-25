/*
 * Lists the libraries embedded in the runnable jar in libraries.json, next to the jar, and signs this list
 * in libraries.json.p7s: a detached CMS signature (DER, SHA-256 with RSA) including the certificate.
 * Run by the sign-libraries execution of pom.xml, which provides project and log.
 */
import java.security.MessageDigest
import java.security.PrivateKey
import java.util.zip.ZipFile
import org.apache.maven.plugin.MojoFailureException
import org.bouncycastle.cert.X509CertificateHolder
import org.bouncycastle.cert.jcajce.JcaCertStore
import org.bouncycastle.cms.CMSProcessableByteArray
import org.bouncycastle.cms.CMSSignedDataGenerator
import org.bouncycastle.cms.jcajce.JcaSignerInfoGeneratorBuilder
import org.bouncycastle.jce.provider.BouncyCastleProvider
import org.bouncycastle.openssl.PEMParser
import org.bouncycastle.openssl.jcajce.JcaPEMKeyConverter
import org.bouncycastle.openssl.jcajce.JceOpenSSLPKCS8DecryptorProviderBuilder
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder
import org.bouncycastle.operator.jcajce.JcaDigestCalculatorProviderBuilder
import tools.jackson.databind.json.JsonMapper

File jar = project.artifact.file
File list = new File(jar.parentFile, 'libraries.json')
File signature = new File(jar.parentFile, 'libraries.json.p7s')
File keyFile = new File(project.basedir, 'signing/key.pem')
File certificateFile = new File(project.basedir, 'signing/certificate.pem')
BouncyCastleProvider provider = new BouncyCastleProvider()

Object readPem(File file) {
    file.withReader('US-ASCII') { new PEMParser(it).readObject() }
}

// A failed build must not leave the files of a previous one next to the new jar
[list, signature].each { it.delete() }

X509CertificateHolder certificate = readPem(certificateFile)
String password = System.getenv().getOrDefault('SIGNING_PASSWORD', 'library-demo')
PrivateKey key
try {
    def decryptor = new JceOpenSSLPKCS8DecryptorProviderBuilder().setProvider(provider).build(password.toCharArray())
    key = new JcaPEMKeyConverter().setProvider(provider).getPrivateKey(readPem(keyFile).decryptPrivateKeyInfo(decryptor))
} catch (Exception e) {
    throw new MojoFailureException("Cannot decrypt ${keyFile}: is SIGNING_PASSWORD right? (${e.message})".toString(), e)
}
def publicKey = new JcaPEMKeyConverter().setProvider(provider).getPublicKey(certificate.subjectPublicKeyInfo)
if (key.modulus != publicKey.modulus) {
    throw new MojoFailureException("${keyFile} is not the key of ${certificateFile}".toString())
}

List<Map<String, String>> libraries = new ZipFile(jar).withCloseable { zip ->
    zip.entries().findAll { it.name.startsWith('BOOT-INF/lib/') && !it.directory }.collect { entry ->
        byte[] digest = zip.getInputStream(entry).withCloseable { MessageDigest.getInstance('SHA-256').digest(it.bytes) }
        [file: entry.name.substring('BOOT-INF/lib/'.length()), sha256: digest.encodeHex().toString()]
    }
}.sort { it.file }
if (!libraries) {
    throw new MojoFailureException("${jar} embeds no library: sign-libraries must run after its repackaging".toString())
}
byte[] content = JsonMapper.builder().build().writerWithDefaultPrettyPrinter().writeValueAsBytes(libraries)

def digests = new JcaDigestCalculatorProviderBuilder().setProvider(provider).build()
def signer = new JcaContentSignerBuilder('SHA256withRSA').setProvider(provider).build(key)
def generator = new CMSSignedDataGenerator()
generator.addSignerInfoGenerator(new JcaSignerInfoGeneratorBuilder(digests).build(signer, certificate))
generator.addCertificates(new JcaCertStore([certificate]))
boolean encapsulate = false
byte[] signed = generator.generate(new CMSProcessableByteArray(content), encapsulate).getEncoded('DER')

list.bytes = content
signature.bytes = signed
log.info("Listed and signed ${libraries.size()} libraries in ${list}")
