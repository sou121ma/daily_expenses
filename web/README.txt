========================================================================
YOUR EXPENSES — RESPONSIVE PHP WEBSITE (v1.1)
Deployment Guide for: https://sou121ma.thsite.top/your_expence
========================================================================

OVERVIEW
--------
Your Expenses Website is a lightweight, modern, responsive PHP + JSON
expense dashboard built as the web companion for Your Expenses Android
App (Version 1.1).

- Live Website URL:  https://sou121ma.thsite.top/your_expence
- Admin Panel URL:   https://sou121ma.thsite.top/your_expence/admin
- Zero database required (no MySQL, no Firebase).
- Single fixed JSON data file: /data/Your_Expenses_Backup.json
- Public Homepage is completely read-only.
- Admin Panel (/admin) lets you upload & replace Your_Expenses_Backup.json
  and clear temporary website cache with no login/password required.
- Compatible with PHP 8.0+ on Apache / cPanel / VistaPanel (thsite.top).


INSTALLATION STEPS (cPanel / VistaPanel / thsite.top)
-----------------------------------------------------
1. Open your hosting File Manager (cPanel or VistaPanel).
2. Navigate to your website web root folder:
   - On thsite.top / VistaPanel: open "htdocs"
   - On standard cPanel: open "public_html"
3. Create a subfolder named:
   your_expence
   (Full path: htdocs/your_expence  OR  public_html/your_expence)
4. Open the "your_expence" folder, click "Upload", and select
   "your_expence.zip".
5. Extract "your_expence.zip" directly inside the "your_expence" folder.
   - All files extract directly into "your_expence/" with no extra
     nested folder.
   - Verify that "index.php" sits directly at:
     htdocs/your_expence/index.php  (or public_html/your_expence/index.php)
6. Verify folder permissions (usually automatic):
   - your_expence/data/   -> 755 (writable by PHP)
   - your_expence/cache/  -> 755 (writable by PHP)
   - your_expence/data/Your_Expenses_Backup.json -> 644
7. Ensure PHP 8.0 or higher is selected in your hosting panel.
8. Optionally delete "your_expence.zip" after extracting.


ACCESSING YOUR WEBSITE
----------------------
- Public Read-Only Dashboard:
  https://sou121ma.thsite.top/your_expence

- Admin Upload & Cache Panel:
  https://sou121ma.thsite.top/your_expence/admin


UPDATING EXPENSE DATA FROM YOUR ANDROID APP
-------------------------------------------
1. Open the "Your Expenses" Android app (v1.1) and tap "Create Backup"
   to export your JSON backup file.
2. Open https://sou121ma.thsite.top/your_expence/admin in your browser.
3. Drag and drop (or select) your exported .json backup file.
4. Click "Upload & Update Website".
5. The server validates the JSON structure, writes to a temporary file,
   and atomically replaces data/Your_Expenses_Backup.json.
   - Invalid files never overwrite your working backup.
   - No duplicate or timestamped backup files are created.
   - Visit https://sou121ma.thsite.top/your_expence to immediately see
     your updated KPI cards, monthly sheets, daily details, and charts.


SUPPORT & ATTRIBUTION
---------------------
Created by Soumajit Maity
Mobile: 7585081578
WhatsApp: https://wa.me/917585081578
Facebook: https://www.facebook.com/sou121ma
Instagram: https://www.instagram.com/sou121ma
