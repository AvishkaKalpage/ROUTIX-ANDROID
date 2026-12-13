# ROUTIX release signing

ROUTIX 1.0.0 was built as an Android App Bundle and signed with a dedicated RSA upload key.

## Keep the upload key safe

- Keep the JKS keystore private.
- Keep the keystore password and key password separate from the keystore file.
- Never commit the keystore, password, or a Base64 copy of the keystore to this public repository.
- Keep at least two secure backups.
- Use the same upload key for every future app bundle unless you request an upload-key reset through Play Console.

## Google Play

For a new app, enable Play App Signing in Play Console. Google manages the app-signing key used for distributed APKs; the developer keeps the separate upload key used to sign each AAB upload.

The public upload certificate can be supplied to Play Console if requested. The certificate is not secret; the JKS private key and passwords are.

## Local signing command

With a JDK installed, the signed bundle can be verified with:

```bash
jarsigner -verify -verbose -certs ROUTIX-1.0.0-playstore.aab
```

To sign a future unsigned bundle using the same key:

```bash
jarsigner -keystore routix-upload-key.jks -sigalg SHA256withRSA -digestalg SHA-256 -signedjar app-release-signed.aab app-release-unsigned.aab routix-upload
```

Do not place the keystore password directly in shell history on a shared device. Use the JDK password prompt or a secure secret manager.
