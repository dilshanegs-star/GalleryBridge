# GalleryBridge (Android MVP)

GalleryBridge has two Android apps: **Sender** stays on the phone at home, and **Receiver** is used on the phone you carry. Sender reads photos and videos only after the device owner grants Android media permission. Receiver browses the list and requests selected original files.

## Privacy and relay behavior

The Cloudflare Worker in `cloudflare/` routes live WebSocket messages between the two phones. It does not write photo data to disk or keep a gallery. App messages and media chunks are encrypted with AES-GCM before they leave a phone; the relay sees ciphertext and connection metadata. Pair only devices you trust and use a long, random pairing secret.

The current MVP sends requested files through the relay; it does not attempt direct peer-to-peer networking. Sender must be open, connected, and allowed to run with its ongoing Android notification. Android may stop background work, so access is unavailable while Sender is stopped or offline. This MVP does not silently restart after reboot.

## Deploy the free relay

1. Create a Cloudflare account and use the Workers Free plan. Cloudflare currently states that Workers can be started without a credit card. Durable Objects on the Free plan have daily request and compute quotas; if a free quota is exceeded, further operations fail until the quota resets.
2. From the `cloudflare/` directory, install Wrangler and deploy with `npx wrangler deploy`. On the first deploy Wrangler asks you to sign in to Cloudflare. The config provisions a SQLite-backed Durable Object namespace, but this relay code does not write media or pairing data to storage.
3. Copy the deployed Worker hostname. Enter it in both apps as a secure WebSocket address, for example `wss://<worker-name>.<your-account-subdomain>.workers.dev`.

Cloudflare Durable Objects use WebSocket hibernation so idle connections do not keep an object actively running. The Free plan includes up to 100,000 Durable Object requests per day and 13,000 GB-seconds per day. GalleryBridge uses small encrypted chunks; a large number of requests or long active use may exceed free quotas, in which case transfers can stop until quotas reset. Do not switch to a paid plan unless you choose to.

## Build the Android apps

The GitHub Actions workflow builds debug APKs when source changes are pushed to the repository or when the workflow is started manually. It publishes the Sender and Receiver APKs as a workflow artifact. Install Receiver on your everyday phone, create a long pairing secret, then use the same secret and relay hostname in Sender at home. Choose full photos and videos access when Android offers a limited-access choice.

## Current limits

- Android 14 and later may offer partial photo access. Choose full access for the complete gallery.
- The relay forwards encrypted file chunks but does not store them. Cloudflare can still observe traffic volume and connection metadata.
- The sender phone must remain powered, online, and running the foreground service. Android battery settings may need to allow GalleryBridge to run in the background.
- The MVP is intended for two trusted devices. Rotate the pairing secret if it is exposed.
