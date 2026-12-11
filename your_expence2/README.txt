====================================================================
YOUR EXPENSES 2.0 — PREMIUM ANIMATED PHP WEBSITE DEPLOYMENT GUIDE
====================================================================

Live URLs
---------
- Public Website (Read-Only): https://sou121ma.thsite.top/your_expence2
- Admin Panel (No Login)    : https://sou121ma.thsite.top/your_expence2/admin

Completely Independent Project
------------------------------
This project lives exclusively inside `/your_expence2/` and uses its own
`data/Your_Expenses_Backup.json` and `cache/` directory. It does not touch,
modify, or interfere with your previous `/your_expence/` website.

Hosting Requirements
--------------------
- Shared PHP Hosting with Apache (.htaccess enabled)
- PHP 8.0 or newer
- No MySQL, no Firebase, no Node.js, no build tools required

Folder Layout After Extraction
------------------------------
public_html/your_expence2/
├── index.php
├── .htaccess
├── README.txt
├── admin/
│   ├── index.php
│   ├── upload.php
│   └── clear-cache.php
├── api/
│   └── expenses.php
├── includes/
│   ├── config.php
│   ├── functions.php
│   ├── header.php
│   └── footer.php
├── data/
│   ├── .htaccess
│   ├── index.php
│   └── Your_Expenses_Backup.json
├── assets/
│   ├── css/
│   │   ├── style.css
│   │   └── admin.css
│   ├── js/
│   │   ├── animations.js
│   │   ├── app.js
│   │   └── admin.js
│   ├── images/
│   └── icons/
└── cache/
    ├── .htaccess
    ├── .gitkeep
    └── index.php

Installation Steps (thsite.top / cPanel / VistaPanel)
-----------------------------------------------------
1. Open your hosting File Manager (or connect via an FTP client such as FileZilla).
2. Navigate to `public_html/` (or `htdocs/` on VistaPanel/InfinityFree/thsite.top).
3. Create a folder named `your_expence2`.
4. Upload `your_expence2.zip` inside `your_expence2/` and extract it directly there
   (or unzip `your_expence2.zip` on your device first and upload the extracted files
   via FTP if your browser file manager times out on ZIP uploads).
5. Confirm `index.php` is directly at `your_expence2/index.php` and
   `admin/index.php` is at `your_expence2/admin/index.php`.
6. Check folder permissions:
   - `your_expence2/data/`  -> 755 (writable by PHP)
   - `your_expence2/cache/` -> 755 (writable by PHP)
   - `your_expence2/data/Your_Expenses_Backup.json` -> 644
7. Visit:
   - https://sou121ma.thsite.top/your_expence2
   - https://sou121ma.thsite.top/your_expence2/admin

Updating Your Expenses Data
---------------------------
1. Export a JSON backup from the Your Expenses (v1.1) Android app.
2. Open https://sou121ma.thsite.top/your_expence2/admin.
3. Drag and drop your `.json` file (max 12 MB), confirm replacement, and upload.
4. The server validates JSON syntax and Your Expenses structure, then atomically
   replaces `data/Your_Expenses_Backup.json` without creating extra files.

Cache Management
----------------
- Click "Clear Cache" in `/admin` to safely remove temporary files inside `cache/`
  and bump the asset version token so browsers receive fresh styles and scripts.
- `data/Your_Expenses_Backup.json` and all PHP, CSS, JS, and SVG files are never deleted.
