# IronLock Detox (Personal Device-Owner App Blocker)

An unbreakable personal Android app blocker built with **Device Owner** enforcement and a **Fixed Lock Timer** (no cancel button or early exit).

## Why it is much harder to bypass
1. **OS-level App Suspension (`setPackagesSuspended`)**: Android itself disables and greys out locked apps until the timer finishes. Even if you reboot or force-stop the UI, Android keeps them suspended.
2. **Uninstall Lock (`setUninstallBlocked`)**: Android refuses uninstalling IronLock while Device Owner is active and a lock is running.
3. **Anti-Clock-Tampering**:
   - Enforces `UserManager.DISALLOW_CONFIG_DATE_TIME` during active locks so you cannot fast-forward the date/time in Settings.
   - Uses monotonic uptime (`SystemClock.elapsedRealtime()`) for active countdowns.
4. **Safe Mode & New Install Blocks**:
   - Blocks Safe Mode (`DISALLOW_SAFE_BOOT`), guest/extra user profiles (`DISALLOW_ADD_USER`), APK sideloading (`DISALLOW_INSTALL_UNKNOWN_SOURCES`), and optionally Play Store installs (`DISALLOW_INSTALL_APPS`).
5. **Secondary Accessibility Guard**: Blocks tampering with Accessibility, Device Admin, Date/Time, and App Info screens in Settings.

---

## Building the APK & Setting Up Device Owner (Windows)

Run the helper script from a normal PowerShell window inside this project folder:

```powershell
cd C:\Users\zakif\.gemini\antigravity\scratch\IronLockDetox
powershell -ExecutionPolicy Bypass -File .\setup_and_build.ps1
```

### One-Time Phone Setup for Device Owner
For Android to allow `dpm set-device-owner`:
1. Enable **Developer Options** -> **USB Debugging** on your phone and connect it via USB.
2. Temporarily remove all accounts on the phone (**Settings > Passwords & accounts**, remove Google/work accounts — you can sign right back in immediately after step 4!).
3. Install the built APK:
   ```powershell
   adb install -r app\build\outputs\apk\debug\app-debug.apk
   ```
4. Activate Device Owner:
   ```powershell
   adb shell dpm set-device-owner com.ironlock.detox/.admin.IronLockDeviceAdminReceiver
   ```
5. Sign back into your Google account, open **IronLock Detox**, enable **Accessibility Guard** and **Unrestricted Battery**, pick your apps & timer, and lock!
