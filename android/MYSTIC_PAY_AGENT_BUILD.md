# Mystic Pay Agent — Android APK build

This is a private Android companion app for the Mystic Game Shop payment workflow.
It filters MFS incoming-payment SMS locally and sends only parsed receipt fields to the backend:
provider, amount, transaction ID, sender label, timestamp, and a random app device ID.
It does **not** upload the raw SMS text or the user's full inbox.

## Build without Android Studio

1. Push this project to a GitHub repository (keep `.env` and `.env.local` out of GitHub; the root `.gitignore` excludes them).
2. Open the repository's **Actions** tab.
3. Select **Build Mystic Pay Agent APK** and click **Run workflow**. A push to `main`/`master` that changes the Android app or workflow also starts the build.
4. Open the completed run and download the `mystic-pay-agent-debug-apk` artifact.
5. Extract the artifact ZIP on your computer, transfer `app-debug.apk` to your Android phone, and install it.

The APK is debug-signed for private testing. It is not a Play Store release. Rebuilding on a fresh GitHub runner may produce a different debug signing key; for future in-place updates, configure a persistent private release keystore in GitHub Actions Secrets.

## Android SMS permissions

The manifest declares `READ_SMS` and `RECEIVE_SMS`. The app requests both at runtime. It uses:
- `RECEIVE_SMS` for immediate incoming-SMS broadcasts.
- `READ_SMS` for a manual inbox scan and a WorkManager inbox backfill every 15 minutes, which can catch messages missed by notifications/broadcast delivery. Backfill only checks the most recent seven days and only uploads locally parsed incoming MFS receipts.

**Important Android platform limitation:** `READ_SMS` and `RECEIVE_SMS` are hard-restricted permissions. Android requires the installer to allowlist them at install time. A private sideloaded APK may be installed without the permissions being allowlisted, depending on the installer/device build. The user cannot force-allowlist a hard-restricted permission in ordinary Settings. The app shows its actual permission state and does not claim that SMS monitoring is active unless Android grants the permissions.

If permissions are not granted, the app cannot read the inbox or receive SMS broadcasts. Notification access is not silently enabled as a workaround.

## Backend setup

1. Add a long random secret to the backend environment:

   ```env
   MYSTIC_PAY_AGENT_TOKEN=<random 64+ hex characters>
   ```

   Generate one with:

   ```bash
   node -e "console.log(require('crypto').randomBytes(32).toString('hex'))"
   ```

2. Deploy the backend on a public HTTPS URL. The Android app cannot reach a backend running only on `localhost` on your PC.
3. Open Mystic Pay Agent, enter the backend base URL (for example, `https://your-api-domain.example`) and the same token, then tap **Save & Connect**.
4. Grant the SMS permissions and tap **Scan SMS Inbox Now** to test.

The backend endpoint is `POST /api/payment/agent/sms-receipt` and requires header `X-Mystic-Agent-Token`.
The customer transaction submit endpoint is `POST /api/payment/manual/submit` and requires the customer's normal login token. A receipt only changes an order to paid when provider, transaction ID, and exact amount match a pending order.

## Safety notes

- SMS text is not cryptographic settlement proof. SMS sender IDs can be spoofed, message formats can change, and an MFS account may have separate terms for automated use. Treat this as a private convenience verifier, test with small amounts, and prefer official merchant APIs/provider confirmation for production-grade payment settlement.
- Never put `MYSTIC_PAY_AGENT_TOKEN` in frontend code, a public repo, screenshots, or public GitHub Actions variables.
- Keep the agent on a phone/account you own and control. The app uploads only payment receipt fields after local provider/payment-message filtering.
- WorkManager inbox backfill runs at Android's periodic-work minimum interval (15 minutes); it is not instant. The SMS broadcast receiver is the immediate path.
