====================================================================
YOUR EXPENSES 2.0 — PREMIUM ANIMATED PHP WEBSITE DEPLOYMENT GUIDE
====================================================================

Live URLs
---------
- Public Dashboard : https://sou121ma.thsite.top/your_expence2/
- Admin Panel      : https://sou121ma.thsite.top/your_expence2/admin

Requirements
------------
- Shared PHP Hosting with Apache (.htaccess enabled)
- PHP 8.0 or newer (no MySQL, no Firebase, no external database required)

How to Deploy on thsite.top (or any cPanel / VistaPanel host)
-------------------------------------------------------------
1. Open File Manager and go to your web root (usually `public_html/` or `htdocs/`).
2. Create a new folder named `your_expence2` (so it stays 100% separate from `/your_expence/`).
3. Upload `your_expence2.zip` into `public_html/your_expence2/` and extract it directly there.
   After extracting, `index.php` should sit at:
   `public_html/your_expence2/index.php`
4. Verify folder permissions:
   - `your_expence2/data/`  -> 755 (writable by PHP)
   - `your_expence2/cache/` -> 755 (writable by PHP)
   - `your_expence2/data/Your_Expenses_Backup.json` -> 644
5. Open your browser and visit:
   - https://sou121ma.thsite.top/your_expence2/
   - https://sou121ma.thsite.top/your_expence2/admin

How to Update Your Expenses Data
--------------------------------
1. Open the Your Expenses (v1.1) Android app and export your JSON backup.
2. Open https://sou121ma.thsite.top/your_expence2/admin (no login required).
3. Drag and drop your `.json` file (max 12 MB) and click "Upload & Update Website".
4. The server validates the JSON format and atomically replaces:
   `data/Your_Expenses_Backup.json`
   without leaving extra backup files behind.
5. Refresh the public dashboard to see updated KPIs, monthly cards, and charts immediately.

Cache Management
----------------
- Click "Clear Cache" in `/admin` to remove temporary server cache files inside `/cache`
  and bump the browser asset cache token.
- `data/Your_Expenses_Backup.json` and all PHP, CSS, JS, and SVG files are strictly protected
  and will never be deleted.
