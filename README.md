# GalleryBridge (Android MVP source)

GalleryBridge has two Android apps: **GalleryBridge Sender** stays on the phone at home, and **GalleryBridge Receiver** is used on the phone you carry. The sender reads images/videos only after the device owner grants Android permission. The receiver requests a gallery list or an original file on demand.

## Data handling

The relay in `server/` forwards encrypted messages and file chunks between connected phones in memory. It does not write photo files to disk or keep a photo library. Both apps derive an AES-GCM key from the shared pairing secret, so the relay forwards ciphertext. The secret is a password: share it only with your receiver device. **This MVP routes all requested file data through the relay**; it does not yet use direct peer-to-peer networking with the relay only as a fallback.

The sender must be open and connected, with its ongoing Android notification visible. Android may stop background work, so remote access is unavailable while the sender is stopped or offline. This MVP does not silently auto-start after a reboot.

## Build status

This is source code, not installable APKs. The current workspace has no Android SDK or Gradle installation, so APKs could not be built here. Add the project to an Android build environment or GitHub and run the included workflow to produce debug APKs. The relay also needs a public HTTPS/WSS host; set the relay URL in both app screens.

## Quick start

1. Deploy the included `render.yaml` as a Render Blueprint to create a Free web service with TLS/WSS. It relays only while the phones are connected. Free services can pause after inactivity and have bandwidth limits; photo downloads count as outbound traffic. Set a spend limit or ensure no payment method is attached before using this with large galleries.
2. Build and install `GalleryBridge Receiver` on your everyday phone. Create a strong pairing secret and share it privately to the person setting up the home phone.
3. Install `GalleryBridge Sender` at home. Grant **photos and videos** access, enter the same secret and relay URL, then tap **Start sender**. Keep the app running.
4. On the receiver, connect with the same secret and relay URL, tap **Refresh**, then request a file.

## Important MVP limits

- Android 13+ requests image and video access separately as one runtime permission flow; Android 14+ may offer partial access. Choose full access for the complete gallery.
- The server relays the active transfer, so its operator can observe traffic volume and connection metadata. The file/message payloads are encrypted end-to-end with the shared pairing secret.
- This MVP is for two trusted devices. Rotate the pairing secret if it is exposed. Do not use a short PIN.
- A permanent public relay has hosting and data-transfer costs. No photo storage is used.
