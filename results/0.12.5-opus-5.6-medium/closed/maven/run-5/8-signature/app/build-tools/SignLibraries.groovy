/*
 * Lists the libraries embedded in the runnable jar in libraries.json, and signs this list in libraries.json.p7s.
 * Run by the sign-libraries execution in pom.xml, which provides the "project" and "log" variables.
 */
import org.bouncycastle.asn1.ASN1Encoding
import org.bouncycastle.cert.X509CertificateHolder
import org.bouncycastle.cert.jcajce.JcaCertStore
import org.bouncycastle.cms.CMSException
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
import tools.jackson.databind.json.JsonMapper

import java.security.MessageDigest
import java.security.PrivateKey
import java.util.zip.ZipFile

final String LIBRARIES = 'BOOT-INF/lib/'

File jar = project.artifact.file
File list = new File(jar.parentFile, 'libraries.json')
File signature = new File(jar.parentFile, 'libraries.json.p7s')
File keyFile = new File(project.basedir, 'signing/key.pem')
File certificateFile = new File(project.basedir, 'signing/certificate.pem')
def provider = new BouncyCastleProvider()   // passed explicitly rather than registered in Maven's JVM

void failBuild(String message, Exception cause = null) {
    log.error(message)
    throw new IllegalStateException(message, cause)
}

Object readPem(File file) {
    return file.withReader('US-ASCII') { new PEMParser(it).readObject() }
}

// Never leave the files of a previous build beside a new jar
[list, signature].each { it.delete() }

// --- list

List<Map<String, String>> libraries = new ZipFile(jar).withCloseable { zip ->
    zip.entries().findAll { !it.directory && it.name.startsWith(LIBRARIES) && it.name.endsWith('.jar') }.collect { entry ->
        byte[] hash = MessageDigest.getInstance('SHA-256').digest(zip.getInputStream(entry).withCloseable { it.readAllBytes() })
        [file: entry.name.substring(LIBRARIES.length()), sha256: HexFormat.of().formatHex(hash)]
    }
}.sort { it.file }
if (!libraries) {
    failBuild("No library found in ${jar}: is it the runnable jar?")
}
byte[] content = new JsonMapper().writerWithDefaultPrettyPrinter().writeValueAsBytes(libraries)

// --- sign

String password = System.getenv('SIGNING_PASSWORD')
if (password == null) {
    password = 'library-demo'
}
PrivateKey key = null
try {
    def decryptor = new JceOpenSSLPKCS8DecryptorProviderBuilder().setProvider(provider).build(password.toCharArray())
    def encryptedKey = (PKCS8EncryptedPrivateKeyInfo) readPem(keyFile)
    key = new JcaPEMKeyConverter().setProvider(provider).getPrivateKey(encryptedKey.decryptPrivateKeyInfo(decryptor))
} catch (Exception e) {
    failBuild("Cannot decrypt ${keyFile}: is SIGNING_PASSWORD right? (${e.message})", e)
}
def certificate = (X509CertificateHolder) readPem(certificateFile)

def generator = new CMSSignedDataGenerator()
def digests = new JcaDigestCalculatorProviderBuilder().setProvider(provider).build()
def signer = new JcaContentSignerBuilder('SHA256withRSA').setProvider(provider).build(key)
generator.addSignerInfoGenerator(new JcaSignerInfoGeneratorBuilder(digests).build(signer, certificate))
generator.addCertificates(new JcaCertStore([certificate]))
byte[] signed = generator.generate(new CMSProcessableByteArray(content), false).getEncoded(ASN1Encoding.DER)

// Check the result, which also proves that the key and the certificate belong together
boolean valid = false
try {
    def verifier = new JcaSimpleSignerInfoVerifierBuilder().setProvider(provider).build(certificate)
    valid = new CMSSignedData(new CMSProcessableByteArray(content), signed).signerInfos.signers.every { it.verify(verifier) }
} catch (CMSException e) {
    failBuild("The signature does not match ${certificateFile}: ${e.message}", e)
}
if (!valid) {
    failBuild("The signature does not match ${certificateFile}")
}

list.bytes = content
signature.bytes = signed
log.info("Signed the list of the ${libraries.size()} libraries of ${jar.name} in ${signature}")
