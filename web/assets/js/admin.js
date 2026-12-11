/**
 * Your Expenses — Admin Panel Frontend Controller (Vanilla JS)
 * Handles drag-and-drop JSON upload with animated progress, live metric updates,
 * and Cache Management confirmation modal.
 */
(function () {
  'use strict';

  let selectedFile = null;
  let isUploading = false;
  let isClearingCache = false;

  function formatBytes(bytes) {
    const num = Number(bytes || 0);
    if (num <= 0) return '0 B';
    const units = ['B', 'KB', 'MB', 'GB'];
    const pow = Math.min(Math.floor(Math.log(num) / Math.log(1024)), units.length - 1);
    const val = num / Math.pow(1024, pow);
    return (pow === 0 ? String(num) : val.toFixed(2)) + ' ' + units[pow];
  }

  function showToast(title, message, type) {
    const stack = document.getElementById('toastStack');
    if (!stack) return;
    const toast = document.createElement('div');
    toast.className = 'toast ' + (type || 'info');

    const body = document.createElement('div');
    const tEl = document.createElement('div');
    tEl.className = 'toast-title';
    tEl.textContent = title;
    const mEl = document.createElement('div');
    mEl.className = 'toast-msg';
    mEl.textContent = message;

    body.appendChild(tEl);
    body.appendChild(mEl);
    toast.appendChild(body);
    stack.appendChild(toast);

    setTimeout(function () {
      toast.style.opacity = '0';
      toast.style.transform = 'translateX(20px)';
      toast.style.transition = 'all 240ms ease';
      setTimeout(function () { toast.remove(); }, 250);
    }, 4500);
  }

  // ---------- Theme Sync ----------
  function syncThemeIcons() {
    const isDark = document.documentElement.getAttribute('data-theme') === 'dark';
    const sun = document.getElementById('adminSunIcon');
    const moon = document.getElementById('adminMoonIcon');
    if (sun) sun.style.display = isDark ? 'none' : 'block';
    if (moon) moon.style.display = isDark ? 'block' : 'none';
  }

  function toggleTheme() {
    const current = document.documentElement.getAttribute('data-theme') === 'dark' ? 'dark' : 'light';
    const next = current === 'dark' ? 'light' : 'dark';
    document.documentElement.setAttribute('data-theme', next);
    localStorage.setItem('ye_theme', next);
    syncThemeIcons();
  }

  // ---------- File Selection UI ----------
  function setSelectedFile(file) {
    const fileBar = document.getElementById('selectedFileBar');
    const nameEl = document.getElementById('selectedFileName');
    const sizeEl = document.getElementById('selectedFileSize');
    const submitBtn = document.getElementById('uploadSubmitBtn');
    const input = document.getElementById('backupFileInput');

    if (!file) {
      selectedFile = null;
      if (input) input.value = '';
      fileBar?.classList.remove('visible');
      if (submitBtn) submitBtn.disabled = true;
      return;
    }

    if (!file.name.toLowerCase().endsWith('.json')) {
      showToast('Invalid File Type', 'Please choose a .json backup file exported from Your Expenses.', 'error');
      setSelectedFile(null);
      return;
    }

    if (file.size <= 0) {
      showToast('Empty File', 'The selected JSON file is empty.', 'error');
      setSelectedFile(null);
      return;
    }

    if (file.size > 12 * 1024 * 1024) {
      showToast('File Too Large', 'Maximum allowed backup file size is 12 MB.', 'error');
      setSelectedFile(null);
      return;
    }

    selectedFile = file;
    const targetName = window.__YE_TARGET_FILENAME__ || 'your personal backup JSON';
    if (nameEl) nameEl.textContent = file.name;
    if (sizeEl) sizeEl.textContent = formatBytes(file.size) + ' • Will save as ' + targetName;
    fileBar?.classList.add('visible');
    if (submitBtn) submitBtn.disabled = false;
  }

  function updateProgress(percent, statusText) {
    const wrap = document.getElementById('uploadProgressWrap');
    const fill = document.getElementById('uploadProgressFill');
    const pct = document.getElementById('uploadProgressPercent');
    const status = document.getElementById('uploadProgressStatus');

    wrap?.classList.add('visible');
    if (fill) fill.style.width = Math.max(0, Math.min(100, percent)) + '%';
    if (pct) pct.textContent = Math.round(percent) + '%';
    if (status && statusText) status.textContent = statusText;
  }

  function hideProgress() {
    const wrap = document.getElementById('uploadProgressWrap');
    wrap?.classList.remove('visible');
  }

  // ---------- Live Dashboard Metrics Refresh ----------
  function applyAdminMetrics(res) {
    const setText = function (id, val) {
      const el = document.getElementById(id);
      if (el) el.textContent = val;
    };

    if (res.fileMeta) {
      const fName = res.fileName || res.fileMeta.fileName || window.__YE_TARGET_FILENAME__ || 'Your_Expenses_Backup.json';
      window.__YE_TARGET_FILENAME__ = fName;
      setText('statBackupFileName', fName);
      setText('targetBackupLabel', fName);
      setText('statLastUpload', res.fileMeta.lastModifiedDisplay || 'Just now');
      setText('statFileSize', res.fileMeta.sizeFormatted || '0 B');
    }
    if (res.summary) {
      setText('statTotalMonths', String(res.summary.totalMonths ?? 0));
      setText('statTotalEntries', String(res.summary.totalEntries ?? 0));
    }
    if (res.profile) {
      setText('statProfileName', res.profile.fullName || 'Not set');
    }
    if (res.cache) {
      setText('cacheSizeValue', res.cache.sizeFormatted || '0 B');
      setText('cacheFileCountValue', String(res.cache.fileCount ?? 0));
      setText('cacheAssetVersionValue', res.cache.assetVersion || '');
    }

    setText('statBackupStatus', 'Valid & Active');
    const badge = document.getElementById('adminWebsiteStatusBadge');
    if (badge) {
      badge.className = 'badge-pill success';
      badge.textContent = 'Backup Active';
    }

    // Reveal Download My Current Backup buttons and hide No-Backup Onboarding immediately
    const dlUrl = res.downloadUrl || window.__YE_DOWNLOAD_URL__ || 'download.php';
    ['headerDownloadBackupBtn', 'panelDownloadBackupBtn'].forEach(function (btnId) {
      const dlBtn = document.getElementById(btnId);
      if (dlBtn) {
        dlBtn.setAttribute('href', dlUrl);
        dlBtn.style.display = 'inline-flex';
      }
    });
    const onboarding = document.getElementById('noBackupOnboarding');
    if (onboarding) {
      onboarding.style.display = 'none';
    }
  }

  // ---------- Upload Handler (XMLHttpRequest for real progress animation) ----------
  function handleUploadSubmit(event) {
    event.preventDefault();
    if (isUploading || !selectedFile) return;

    isUploading = true;
    const submitBtn = document.getElementById('uploadSubmitBtn');
    if (submitBtn) submitBtn.disabled = true;
    updateProgress(8, 'Uploading JSON backup...');

    const formData = new FormData();
    formData.append('backup_file', selectedFile);

    const xhr = new XMLHttpRequest();
    const uploadBase = window.__YE_UPLOAD_URL__ || 'upload.php';
    const uploadSep = uploadBase.includes('?') ? '&' : '?';
    xhr.open('POST', uploadBase + uploadSep + '_t=' + Date.now(), true);
    xhr.withCredentials = true;
    xhr.setRequestHeader('Accept', 'application/json');

    xhr.upload.addEventListener('progress', function (e) {
      if (e.lengthComputable && e.total > 0) {
        const pct = Math.min(88, Math.round((e.loaded / e.total) * 88));
        updateProgress(pct, pct >= 85 ? 'Validating JSON structure & replacing file...' : 'Uploading JSON backup...');
      }
    });

    xhr.addEventListener('load', function () {
      isUploading = false;
      let parsed = null;
      try {
        parsed = JSON.parse(xhr.responseText);
      } catch (_e) {
        parsed = null;
      }

      if (xhr.status >= 200 && xhr.status < 300 && parsed && parsed.ok) {
        updateProgress(100, 'Website updated successfully!');
        applyAdminMetrics(parsed);
        showToast('Upload Complete', parsed.message || 'Your_Expenses_Backup.json has been updated.', 'success');
        setSelectedFile(null);
        setTimeout(hideProgress, 1800);
      } else {
        hideProgress();
        if (submitBtn) submitBtn.disabled = !selectedFile;
        const errMsg = (parsed && parsed.error)
          ? parsed.error
          : 'Upload failed (HTTP ' + xhr.status + '). Existing backup was preserved.';
        showToast('Upload Rejected', errMsg, 'error');
      }
    });

    xhr.addEventListener('error', function () {
      isUploading = false;
      hideProgress();
      if (submitBtn) submitBtn.disabled = !selectedFile;
      showToast('Network Error', 'Could not reach upload.php. Please verify your server connection.', 'error');
    });

    xhr.send(formData);
  }

  // ---------- Cache Management Modal & Clear Action ----------
  function openCacheModal() {
    document.getElementById('clearCacheModal')?.classList.add('open');
  }

  function closeCacheModal() {
    if (isClearingCache) return;
    document.getElementById('clearCacheModal')?.classList.remove('open');
  }

  async function executeClearCache() {
    if (isClearingCache) return;
    isClearingCache = true;

    const confirmBtn = document.getElementById('confirmClearCacheBtn');
    const cancelBtn = document.getElementById('cancelClearCacheBtn');
    const origLabel = confirmBtn ? confirmBtn.textContent : 'Yes, Clear Cache';
    if (confirmBtn) {
      confirmBtn.disabled = true;
      confirmBtn.textContent = 'Clearing...';
    }
    if (cancelBtn) cancelBtn.disabled = true;

    try {
      const clearBase = window.__YE_CLEAR_CACHE_URL__ || 'clear-cache.php';
      const clearSep = clearBase.includes('?') ? '&' : '?';
      const res = await fetch(clearBase + clearSep + '_t=' + Date.now(), {
        method: 'POST',
        credentials: 'same-origin',
        cache: 'no-store',
        headers: { 'Accept': 'application/json' }
      });
      const json = await res.json();

      if (res.ok && json.ok) {
        if (json.cache) {
          const sizeEl = document.getElementById('cacheSizeValue');
          const countEl = document.getElementById('cacheFileCountValue');
          const verEl = document.getElementById('cacheAssetVersionValue');
          if (sizeEl) sizeEl.textContent = json.cache.sizeFormatted || '0 B';
          if (countEl) countEl.textContent = String(json.cache.fileCount ?? 0);
          if (verEl) verEl.textContent = json.newAssetVersion || json.cache.assetVersion || '';
        }
        showToast('Cache Cleared', json.message || 'Temporary website cache cleared successfully.', 'success');
      } else {
        showToast('Cache Warning', json.error || json.message || 'Unable to clear some cache files.', 'error');
      }
    } catch (_err) {
      showToast('Network Error', 'Failed to call clear-cache.php.', 'error');
    } finally {
      isClearingCache = false;
      if (confirmBtn) {
        confirmBtn.disabled = false;
        confirmBtn.textContent = origLabel;
      }
      if (cancelBtn) cancelBtn.disabled = false;
      closeCacheModal();
    }
  }

  // ---------- Bootstrap ----------
  document.addEventListener('DOMContentLoaded', function () {
    syncThemeIcons();

    document.getElementById('adminThemeToggle')?.addEventListener('click', toggleTheme);

    const dropzone = document.getElementById('dropzone');
    const fileInput = document.getElementById('backupFileInput');

    dropzone?.addEventListener('click', function () {
      fileInput?.click();
    });
    dropzone?.addEventListener('keydown', function (e) {
      if (e.key === 'Enter' || e.key === ' ') {
        e.preventDefault();
        fileInput?.click();
      }
    });

    fileInput?.addEventListener('change', function () {
      if (fileInput.files && fileInput.files.length > 0) {
        setSelectedFile(fileInput.files[0]);
      }
    });

    ['dragenter', 'dragover'].forEach(function (evtName) {
      dropzone?.addEventListener(evtName, function (e) {
        e.preventDefault();
        e.stopPropagation();
        dropzone.classList.add('dragover');
      });
    });

    ['dragleave', 'drop'].forEach(function (evtName) {
      dropzone?.addEventListener(evtName, function (e) {
        e.preventDefault();
        e.stopPropagation();
        dropzone.classList.remove('dragover');
      });
    });

    dropzone?.addEventListener('drop', function (e) {
      const files = e.dataTransfer?.files;
      if (files && files.length > 0) {
        setSelectedFile(files[0]);
      }
    });

    document.getElementById('clearSelectedFileBtn')?.addEventListener('click', function () {
      setSelectedFile(null);
    });

    document.getElementById('uploadForm')?.addEventListener('submit', handleUploadSubmit);

    // Cache modal bindings
    document.getElementById('openClearCacheModalBtn')?.addEventListener('click', openCacheModal);
    document.getElementById('cancelClearCacheBtn')?.addEventListener('click', closeCacheModal);
    document.getElementById('confirmClearCacheBtn')?.addEventListener('click', executeClearCache);
    document.getElementById('clearCacheModal')?.addEventListener('click', function (e) {
      if (e.target === e.currentTarget) closeCacheModal();
    });
  });
})();
