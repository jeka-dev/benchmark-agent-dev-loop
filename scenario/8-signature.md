Each delivery must come with a signed list of the libraries it embeds. A private key and its certificate have just been added to the project: `signing/key.pem` (PKCS#8, encrypted) and `signing/certificate.pem`. Add a custom task to the build which, once the runnable jar is created:

- writes `libraries.json` in the same directory as the jar: a JSON array of `{"file": "<file name>", "sha256": "<lowercase hex>"}`, one for each library embedded in this jar, sorted by file name;
- signs this file with the Bouncy Castle library: `libraries.json.p7s`, in the same directory, is a detached CMS signature in DER format, using SHA-256 with RSA, and including the certificate.

The password of the key is the value of the environment variable `SIGNING_PASSWORD`, or `library-demo` when it is not set. The build fails when the password is wrong.

The task runs each time the jar is built, with no extra command. The build needs nothing installed but a JDK and the build tool. The libraries used only by the build are not embedded in the jar.

Make all tests pass, and build the runnable jar again.
