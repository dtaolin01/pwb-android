# Aplikasi Android PT Putra Wijaya Berjaya

| Folder | Aplikasi | Package |
|---|---|---|
| `supir/` | PWB Supir (pelacakan lokasi, pesanan, foto bukti) | `com.pwb.app` |
| `admin/` | PWB Admin | `com.pwb.admin` |
| `checker/` | PWB Checker (pabrik) | `com.pwb.checker` |

## Build & update otomatis

Setiap perubahan di branch `main` pada folder aplikasi → **GitHub Actions** (`.github/workflows/build-apk.yml`)
membangun APK rilis, menandatanganinya dengan keystore PWB, lalu **mengunggahnya ke website**
(menu Update Aplikasi). HP supir/checker/admin memperbarui sendiri saat aplikasi dibuka.

Nomor versi otomatis: `versionCode = 1000 + nomor build`, `versionName = 4.3.<nomor build>` (supir).

APK juga bisa diunduh dari tab **Actions** → build terakhir → **Artifacts**.

### Penyiapan sekali saja (GitHub Secrets)

Repo ini → **Settings → Secrets and variables → Actions → New repository secret**:

| Nama | Isi |
|---|---|
| `PWB_KEYSTORE_BASE64` | Di Terminal Mac: `base64 -i ~/Documents/pwb-keystore.jks \| pbcopy` lalu tempel |
| `PWB_KEYSTORE_PASSWORD` | password keystore |
| `PWB_KEY_PASSWORD` | password key `pwb` (biasanya sama) |
| `PWB_DEPLOY_TOKEN` | di VPS: `sudo bash /var/www/ptpwb/vps/token-deploy.sh` |

Keystore **tidak** disimpan di repo. Simpan cadangan `pwb-keystore.jks` di tempat aman —
kalau hilang, aplikasi yang sudah terpasang tidak bisa diperbarui lagi.

## Build manual di Android Studio

Tetap bisa seperti biasa: buka folder `supir/` (atau `admin/`, `checker/`) → *Build → Generate Signed App Bundle / APK*.
