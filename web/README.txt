========================================================================
YOUR EXPENSES — RESPONSIVE PHP WEBSITE (v1.1)
Installation & Hosting Guide (cPanel / Shared PHP Hosting)
========================================================================

OVERVIEW
--------
Your Expenses Website is a lightweight, modern, responsive PHP + JSON
expense dashboard built as the web companion for Your Expenses Android
App (Version 1.1).

- Zero database required (no MySQL, no Firebase).
- Single fixed JSON data file: /data/Your_Expenses_Backup.json
- Public Homepage (/) is completely read-only.
- Admin Panel (/admin) lets you upload & replace Your_Expenses_Backup.json
  and clear temporary website cache with no login/password required.
- Compatible with PHP 8.0+ on standard Apache / cPanel shared hosting.


FOLDER STRUCTURE
----------------
index.php                       Public read-only homepage & dashboard
admin/index.php                 Admin Panel (upload backup & clear cache)
admin/upload.php                JSON validation & atomic replacement API
admin/clear-cache.php           Temporary server cache clearing API
api/expenses.php                Read-only JSON data endpoint
includes/config.php             Fixed paths & settings
includes/functions.php          Reusable PHP validation & analytics logic
data/Your_Expenses_Backup.json  Fixed active JSON backup file
cache/                          Temporary generated cache files only
assets/css/style.css            Responsive glassmorphism Light/Dark theme
assets/js/app.js                Public dashboard & interactive Chart.js logic
assets/js/admin.js              Admin drag-and-drop upload & cache UI logic
assets/images/                  SVG brand logo & favicon
.htaccess                       Apache security & cache-control rules
README.txt                      This guide


INSTALLATION STEPS (cPanel / Shared Hosting)
--------------------------------------------
1. Log in to your hosting account and open cPanel -> File Manager.
2. Navigate to your website root folder (usually "public_html", or a
   subfolder/subdomain directory if hosting on a subdomain).
3. Click "Upload" in the top toolbar and select "your_expence.zip".
4. Once uploaded, return to File Manager, right-click "your_expence.zip",
   and choose "Extract".
   (All files extract directly into public_html — there is no extra
   nested folder inside the ZIP.)
5. Verify folder permissions (cPanel sets these automatically on most hosts):
   - data/   -> 755 (writable by PHP)
   - cache/  -> 755 (writable by PHP)
   - data/Your_Expenses_Backup.json -> 644
6. Ensure your domain is running PHP 8.0 or higher (cPanel -> MultiPHP
   Manager -> select PHP 8.1, 8.2, or 8.3).
7. Delete "your_expence.zip" from public_html after extraction (optional
   cleanup).


ACCESSING THE WEBSITE
---------------------
- Public Read-Only Dashboard:
  https://yourdomain.com/

- Admin Upload & Cache Panel:
  https://yourdomain.com/admin


UPDATING EXPENSE DATA FROM YOUR ANDROID APP
-------------------------------------------
1. Open the "Your Expenses" Android app (v1.1) and tap "Create Backup"
   to export your JSON backup file.
2. Visit https://yourdomain.com/admin in any mobile or desktop browser.
3. Drag and drop (or select) your exported .json backup file.
4. Click "Upload & Update Website".
5. The server validates the JSON structure, writes it to a temporary
   file, and atomically replaces data/Your_Expenses_Backup.json.
   - If the uploaded file is invalid, your existing working backup is
     kept completely safe.
   - No duplicate or timestamped backup files are ever created.
   - Visit https://yourdomain.com/ to immediately see updated KPI cards,
     monthly sheets, daily expense tables/cards, and interactive charts.


OPTIONAL PRIVACY NOTE FOR /admin
--------------------------------
Per your specification, /admin has no built-in password or login screen.
If you ever wish to restrict public visitors from opening /admin on a
live domain, you can enable cPanel -> Directory Privacy on the /admin
folder at any time without editing any website code.


SUPPORT & ATTRIBUTION
---------------------
Created by Soumajit Maity
Mobile: 7585081578
WhatsApp: https://wa.me/917585081578
Facebook: https://www.facebook.com/sou121ma
Instagram: https://www.instagram.com/sou121ma
