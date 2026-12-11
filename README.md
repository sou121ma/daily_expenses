# Your Expenses — V2.0 (Android App + Dual Web Portals)

**Your Expenses** is an offline-first personal daily & monthly expense management ecosystem built for Bengali- and English-speaking users (**Banglish** UI). Track daily commute, meals, and custom costs offline on Android, export a lossless JSON backup, and view interactive charts, monthly summaries, and detailed reports on either the **Modern** or **Classic** companion web portals.

---

## Live Website Links

| Portal | Description | Live URL |
| :--- | :--- | :--- |
| **Modern Website** | Premium dark purple/blue/cyan glassmorphism dashboard with animations & interactive charts | [https://sou121ma.thsite.top/your_expence2](https://sou121ma.thsite.top/your_expence2) |
| **Modern Admin Panel** | Upload, replace, or download your personal JSON backup & manage cache | [https://sou121ma.thsite.top/your_expence2/admin](https://sou121ma.thsite.top/your_expence2/admin) |
| **Classic Website** | Clean emerald & gold sidebar ledger with Light/Dark theme & reports | [https://sou121ma.thsite.top/your_expence](https://sou121ma.thsite.top/your_expence) |
| **Classic Admin Panel** | Upload, replace, or download your personal JSON backup & manage cache | [https://sou121ma.thsite.top/your_expence/admin](https://sou121ma.thsite.top/your_expence/admin) |

> **Shared Session Sync:** Logging in with your 10-digit mobile number on **any** of the 4 URLs automatically keeps you logged in across all 4 portals. Clicking **Logout** (top-right) on any portal logs you out everywhere immediately.

---

## Deliverables & Project Structure

This repository contains **three independent deliverables**:

```text
├── app/                     # Deliverable 1: Android App (Version V2.0, Kotlin + Jetpack Compose)
├── your_expence2/           # Deliverable 2 Source: Modern Website
├── your_expence2.zip        # Ready-to-upload Modern Website archive (extract to /your_expence2)
├── web/                     # Deliverable 3 Source: Classic Website
├── your_expence.zip         # Ready-to-upload Classic Website archive (extract to /your_expence)
└── README.md                # Full ecosystem documentation
```

---

## 1. Android Application (`Your Expenses` — Version `V2.0`)

### Technical Specifications
- **App Name:** `Your Expenses`
- **Version Name:** `V2.0` (`versionCode = 3`)
- **Application ID:** `com.aistudio.yourexpenses.mkrvtp`
- **Minimum SDK:** Android 7.0 (API 24) | **Target / Compile SDK:** API 36
- **Tech Stack:** Kotlin, Jetpack Compose, Material Design 3, Room (SQLite), Coroutines & `StateFlow`
- **Language Style:** Natural **Banglish** (simple Bengali mixed with familiar English terms like *Mobile Number*, *Backup*, *Restore*, *Settings*, *Custom Costs*)

### Key Android Features
- **Zero-Login Offline Setup:** First launch asks only for **Full Name** and **10-digit Mobile Number** (no Google Sign-In, no password, no OTP, no internet required). Saved locally in Room/SQLite.
- **Profile Management & Mobile Warning:** Displays your saved name in the top header with an **Edit Profile** action in the top-right corner. Changing your mobile number displays a clear Banglish warning noting that websites map backups by mobile number.
- **Lightweight V2.0 Home Page:**
  - **Website Access Cards:** Direct one-tap buttons to open **Modern View**, **Modern Admin**, **Classic View**, and **Classic Admin** in your external browser.
  - **Conditional First-Time Instructions:** Automatically shown **only** when `0` monthly ledgers exist, guiding both **Existing Users** (Option A: 7-step restore guide + quick Restore button) and **New Users** (Option B: 5-step start guide + Create New Month button). Automatically hides once your first month is created or restored.
  - **Monthly Expense Files:** Create and manage monthly ledgers with Daily Cards View.
  - **Daily Expense Tracking:** Predefined categories (**Auto**, **Train**, **Metro**, **Tiffin**, **Bus**, **Lunch**) + unlimited **Custom Costs** (name + amount) + daily remarks/notes.
  - **PDF Export & Management:** Generate, view, share, and manage monthly PDF expense reports.
  - **JSON Backup & Restore:** One-tap full JSON backup export (`Your_Expenses_Backup.json`, `backupVersion = 2`) and lossless restore preserving all profile info, months, daily entries, custom costs, and remarks.
  - **Settings — Storage & Cache:** Inspect app storage usage and safely clear temporary cache without affecting saved expense data.

---

## 2. Modern Website (`your_expence2.zip`)

- **Live URL:** [https://sou121ma.thsite.top/your_expence2](https://sou121ma.thsite.top/your_expence2)
- **Admin Panel:** [https://sou121ma.thsite.top/your_expence2/admin](https://sou121ma.thsite.top/your_expence2/admin)
- **Tech Stack:** PHP 8.0+ (PDO MySQL), HTML5, CSS3, Vanilla JavaScript, GSAP + ScrollTrigger, Chart.js 4
- **Design System:** Premium dark theme with purple, blue, and cyan gradients, glassmorphism cards, animated counters, subtle ambient visual effects, and responsive mobile-first layouts.
- **Highlights:**
  - Welcome & Introduction landing page with **Download Your Expenses App** button and 10-digit Mobile Number login.
  - Full KPI overview (Total Expenses, Months, Entries, Current Month, Previous Month), Monthly Ledgers, Daily Breakdown with search/filters, and interactive Chart.js analytics.
  - **Banglish 7-Step Onboarding** (`আপনার কোনো Backup File পাওয়া যায়নি!`) when a logged-in user has not uploaded a backup yet.
  - **Admin Panel** with drag-and-drop JSON upload, real-time progress indicator, **Download My Current Backup** (lossless verbatim JSON), and safe temporary Cache Management.

---

## 3. Classic Website (`your_expence.zip`)

- **Live URL:** [https://sou121ma.thsite.top/your_expence](https://sou121ma.thsite.top/your_expence)
- **Admin Panel:** [https://sou121ma.thsite.top/your_expence/admin](https://sou121ma.thsite.top/your_expence/admin)
- **Tech Stack:** PHP 8.0+ (PDO MySQL), HTML5, CSS3, Vanilla JavaScript, Chart.js 4
- **Design System:** Clean **Emerald & Gold** responsive sidebar dashboard with built-in **Light & Dark Mode** toggle.
- **Highlights:**
  - Shares the exact same multi-user backend, MySQL mapping, shared session/logout, individual JSON backup storage, Welcome/Login screen, and Banglish 7-step No-Backup Onboarding as the Modern Website.
  - Includes Daily Cards & Table View toggle for monthly inspection, 5 interactive Chart.js charts (Monthly Comparison, Category Breakdown, Daily Trend, Custom Costs Breakdown, and Stacked Overview), and full Admin Panel upload/download/cache tools.

---

## Shared Multi-User Architecture & Data Isolation

Both websites operate independently in UI while sharing one unified data and session layer:

1. **MySQL Mapping Table (`user_expense_backups`):** Stores only `mobile_number` → `file_name` mappings using PDO prepared statements. Existing tables are never dropped or modified.
2. **Individual JSON Backup Isolation:** Each user's backup is stored verbatim as `<10-digit-mobile>_Your_Expenses_Backup.json` inside a shared protected folder (`../shared_data/backups/` with `.htaccess` & `index.php` 403 guards). Client-supplied filenames are never trusted.
3. **Lossless Android Compatibility:** Uploaded JSON bytes are validated against the `Your Expenses` schema (`appName: "Your Expenses"`, `backupVersion >= 1`) and written atomically without altering any fields or amounts. Downloading from either Admin Panel returns the exact original file ready for Android App Restore.
4. **Shared PHP Session (`YE_SHARED_SESSID`):** Configured identically across `/your_expence` and `/your_expence2` with cookie path `/` and shared session directory (`../shared_data/sessions/`).
5. **Per-User Cache Isolation:** Derived dashboard payload caches are stored per user (`cache/payload_<mobile>.json`) inside each site's `/cache/` directory. Clearing cache never touches user backups or active sessions.

> **Security Note:** Mobile-number-only login (without password or OTP) is designed as **convenience-based identity selection** for quick personal dashboard access—not verified authentication. Users should click **Logout** when finished on shared devices.

---

## Deployment & Setup Guide

### A. Shared Hosting Setup (Both Websites)

1. **Upload & Extract ZIPs** into separate folders under `public_html/`:
   ```text
   public_html/
   ├── shared_config.php       # Recommended: single config shared by BOTH sites
   ├── shared_data/            # Auto-created by PHP with 403 protection
   │   ├── backups/            # Individual <mobile>_Your_Expenses_Backup.json files
   │   └── sessions/           # Shared PHP session files
   ├── your_expence/           # Extract your_expence.zip here (Classic)
   └── your_expence2/          # Extract your_expence2.zip here (Modern)
   ```

2. **Create MySQL Table** (also auto-created via `CREATE TABLE IF NOT EXISTS` on first connection):
   ```sql
   CREATE TABLE IF NOT EXISTS user_expense_backups (
       id INT AUTO_INCREMENT PRIMARY KEY,
       mobile_number VARCHAR(20) NOT NULL UNIQUE,
       file_name VARCHAR(255) NOT NULL
   ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
   ```

3. **Configure Credentials Once** by creating `public_html/shared_config.php` (automatically detected by both websites):
   ```php
   <?php
   define('DB_HOST', 'your_mysql_host');
   define('DB_PORT', 3306);
   define('DB_NAME', 'your_database_name');
   define('DB_USERNAME', 'your_database_username');
   define('DB_PASSWORD', 'your_database_password');
   define('DB_CHARSET', 'utf8mb4');

   // Direct link to your Your Expenses V2.0 Android APK:
   define('APP_DOWNLOAD_URL', 'https://your-domain.com/Your_Expenses_V2.0.apk');
   ```
   *(Alternatively, configure the same constants directly inside both `your_expence/includes/config.php` and `your_expence2/includes/config.php`.)*

4. **Server Requirements:** PHP 8.0+ with `PDO` and `pdo_mysql` enabled, and writable (`755`) permissions on `shared_data/` and each site's `cache/` directory.

---

### B. Android App Build & Verification

```bash
# Run unit & Robolectric tests
./gradlew :app:testDebugUnitTest

# Build debug APK
./gradlew :app:assembleDebug
```

---

## JSON Backup Format Reference

```json
{
  "appName": "Your Expenses",
  "appVersion": "V2.0",
  "backupVersion": 2,
  "exportedAt": 1733800000000,
  "profile": {
    "fullName": "Soumajit Maity",
    "mobileNumber": "7585081578"
  },
  "months": [
    {
      "id": "2026-12",
      "year": 2026,
      "month": 12,
      "monthName": "December",
      "daysInMonth": 31,
      "monthGrandTotal": 425.5,
      "entries": [
        {
          "id": "2026-12_01",
          "dayOfMonth": 1,
          "autoAmount": 40.0,
          "trainAmount": 20.0,
          "metroAmount": 0.0,
          "tiffinAmount": 35.0,
          "busAmount": 15.0,
          "lunchAmount": 120.5,
          "customCosts": [
            { "id": "c1", "name": "Tea & Snacks", "amount": 195.0 }
          ],
          "note": "Office commute",
          "totalAmount": 425.5
        }
      ]
    }
  ]
}
```

---

## Creator & Contact

- **Creator:** Soumajit Maity
- **Contact / WhatsApp:** [+91 7585081578](https://wa.me/917585081578)
- **Facebook:** [facebook.com/sou121ma](https://www.facebook.com/sou121ma)
- **Instagram:** [instagram.com/sou121ma](https://www.instagram.com/sou121ma)
