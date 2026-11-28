# Browsa release signing

This is the encrypted PKCS#12 backup for the regular Android app, package `com.ecora.downloader`. Base64 is only a transport encoding; the keystore itself is encrypted, and its unique high-entropy passphrase is stored separately by the owner.

- Alias: `browsa-release`
- Certificate SHA-256: `3963fb5bdd50a7ba2a790304cf0652ce2a685f6521007cef2416cceaafee317d`

## Restore and sign

Decode the encrypted keystore to a private directory outside the repository:

```sh
umask 077
base64 -d signing/Browsa-release.p12.b64 > /private/path/Browsa-release.p12
read -rsp 'Keystore passphrase: ' BROWSA_KEYSTORE_PASSWORD
export BROWSA_KEYSTORE_PASSWORD
apksigner sign --ks /private/path/Browsa-release.p12 --ks-type PKCS12 --ks-key-alias browsa-release --ks-pass env:BROWSA_KEYSTORE_PASSWORD --key-pass env:BROWSA_KEYSTORE_PASSWORD --out Browsa.apk aligned.apk
unset BROWSA_KEYSTORE_PASSWORD
apksigner verify --print-certs Browsa.apk
```

Retrieve the passphrase from the owner's private recovery file, Browsa-Signierpasswort.txt, or their password manager. Never commit the password, decoded keystore, or environment values. Keep the certificate unchanged for future updates.
