# Vedyam app: making the Android APK

The APK is a Vedyam shell, with the logo, icon and dark navy screen. It opens the portal's `/app/` at **https://tracker.joneja213.in**. Every login works in it:
- sales person and Sales Head
- gate (Security) and Plant Head
- Logistics, Driver and Production incharge

What the APK does on its own, so older phones work too:
- **Photos** open the camera straight away (bills, ODO, Aadhaar, receiving, CNG slip, vehicle papers).
- **Location** for attendance and visits.
- **📷 Scan** reads the pallet barcode with its own scanner. It does not need a new Chrome.
- **🖨 Print labels** goes through Android printing. This covers a Wi-Fi printer, or a Bluetooth / USB (OTG) label printer once the printer maker's print app (print service) is installed. The paper is 100 × 70 mm.
- **Screens update by themselves** with each tracker release. A new APK is only needed if the shell changes (icon, name, address).
- Android 5.0 and newer.

The APK is built free by GitHub in the cloud. Nothing has to be installed on the PC or the server.

## One-time setup (about 15 minutes)
1. **Repository.** Sign in at github.com ▸ **New repository** ▸ name `vedyam-app` ▸ **Private** ▸ Create.
2. **Upload.** Unzip `vedyam_app_repo.zip`. In the repository, open **Add file ▸ Upload files**, drag in the folders **`.github`** and **`vedyam_app_android`**, then click **Commit changes**.
   - If the `.github` folder is hidden on the PC, turn on *View ▸ Hidden items* in Windows Explorer.
3. **Portal address.** Open **Settings ▸ Secrets and variables ▸ Actions ▸ Variables ▸ New repository variable**:
   - Name `PORTAL_URL`
   - Value `https://tracker.joneja213.in`
4. **Signing key.** On the same page, open **Secrets ▸ New repository secret** and add the four secrets written in `SIGNING_KEY_KEEP_SAFE.txt`, which is inside `vedyam_app_signing_key_KEEP_SAFE.zip`:
   - `ANDROID_KEYSTORE_BASE64`
   - `ANDROID_KEYSTORE_PASSWORD`
   - `ANDROID_KEY_ALIAS`
   - `ANDROID_KEY_PASSWORD`

   Keep that key zip in **two safe places** and never share it. Every later APK must be signed with this same key, or it will not install over the old one.

## Build the APK
1. Open **Actions ▸ Build Vedyam APK ▸ Run workflow**.
2. Type the version: `1.0.0` the first time, then `1.0.1` and so on. Then click **Run workflow**.
3. After about 8 minutes, open the finished run and download **Vedyam-apk-1.0.0** under *Artifacts*. The zip holds `Vedyam-1.0.0.apk`.
   - If the file is called `…TEST-ONLY.apk`, the key secrets are missing. Don't hand that one out.
   - If the run is red, open it, copy the red lines and send them to me.

## Put it on the phones
1. Send the APK on WhatsApp.
2. On the phone, tap it. Android asks once to **allow installs from WhatsApp** (or from the file manager). Allow it, then tap **Install**.
3. Play Protect may say *unknown app*. Tap **More details ▸ Install anyway**.
4. Open **Vedyam** and sign in with the app login. The first time, allow the **Camera** and **Location** ("While using the app").
5. The phone can keep the Chrome version too. Both use the same login.

## Updates
- **Screens:** they come with every tracker release. Nothing needs doing on the phones.
- **A new APK:** run the workflow with a higher version (for example `1.0.1`) and send the new APK. It installs over the old one and keeps the login, as long as it is signed with the same key.
- **2027:** Google will ask apps installed outside the Play Store to come from a verified developer. Before then, register Vedyam once in the Android Developer Console (identity check only; no Play Store listing).
