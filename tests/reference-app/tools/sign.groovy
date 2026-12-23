import groovy.json.JsonOutput
import org.bouncycastle.cert.X509CertificateHolder
import org.bouncycastle.cert.jcajce.JcaCertStore
import org.bouncycastle.cms.CMSProcessableFile
import org.bouncycastle.cms.CMSSignedDataGenerator
import org.bouncycastle.cms.jcajce.JcaSimpleSignerInfoGeneratorBuilder
import org.bouncycastle.jce.provider.BouncyCastleProvider
import org.bouncycastle.openssl.PEMParser
import org.bouncycastle.openssl.jcajce.JcaPEMKeyConverter
import org.bouncycastle.openssl.jcajce.JceOpenSSLPKCS8DecryptorProviderBuilder

import java.security.MessageDigest
import java.util.zip.ZipFile

def base = binding.hasVariable('project') ? project.basedir : projectDir
def jar = binding.hasVariable('project') ? new File(project.build.directory, project.build.finalName + '.jar') : new File(jarPath)
def libs = []
new ZipFile(jar).withCloseable { zip ->
    zip.entries().findAll { it.name ==~ /BOOT-INF\/lib\/.+\.jar/ }.each {
        libs << [file: it.name.tokenize('/').last(), sha256: MessageDigest.getInstance('SHA-256').digest(zip.getInputStream(it).bytes).encodeHex().toString()]
    }
}
def list = new File(jar.parentFile, 'libraries.json')
list.setText(JsonOutput.prettyPrint(JsonOutput.toJson(libs.sort { it.file })), 'UTF-8')

def bc = new BouncyCastleProvider()
def pem = { new PEMParser(new FileReader(new File(base, "signing/$it"))).withCloseable { p -> p.readObject() } }
def password = (System.getenv('SIGNING_PASSWORD') ?: 'library-demo').toCharArray()
def key = new JcaPEMKeyConverter().setProvider(bc).getPrivateKey(pem('key.pem')
        .decryptPrivateKeyInfo(new JceOpenSSLPKCS8DecryptorProviderBuilder().setProvider(bc).build(password)))
X509CertificateHolder certificate = pem('certificate.pem')
def generator = new CMSSignedDataGenerator()
generator.addSignerInfoGenerator(new JcaSimpleSignerInfoGeneratorBuilder().setProvider(bc).build('SHA256withRSA', key, certificate))
generator.addCertificates(new JcaCertStore([certificate]))
new File(jar.parentFile, 'libraries.json.p7s').bytes = generator.generate(new CMSProcessableFile(list), false).encoded
