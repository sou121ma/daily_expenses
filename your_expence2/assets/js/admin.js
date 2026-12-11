/* ==========================================================================
   Your Expenses 2.0 — Password-Free Admin Panel AJAX Controller
   - Drag & Drop + Browse JSON File Upload (max 12 MB)
   - Upload Confirmation Modal + Animated Progress Bar + Automatic Retry
   - Live Update of all 8 Admin Metrics (incl. Current Month Expenses)
   - Safe Cache Management Modal + Animated Clearing Process
   ========================================================================== */

(function () {
  'use strict';

  const A = window.YE2Anim;
  const MAX_BYTES = Number(window.__YE2_MAX_BYTES__) || 12 * 1024 * 1024;

  let selectedFile = null;
  let isUploading = false;
  let isClearingCache = false;

  function formatBytes(bytes) {
    const b = Number(bytes) || 0;
    if (b <= 0) return '0 B';
    const units = ['B', 'KB', 'MB', 'GB'];
    const idx = Math.min(Math.floor(Math.log(b) / Math.log(1024)), units.length - 1);
    const val = b / Math.pow(1024, idx);
    return (idx === 0 ? String(b) : val.toFixed(2)) + ' ' + units[idx];
  }

  function setText(id, text) {
    const el = document.getElementById(id);
    if (el) el.textContent = text;
  }

  function updateAllMetrics(resp) {
    const fm = resp.fileMeta || {};
    const sum = resp.summary || {};
    const meta = resp.meta || {};
    const prof = resp.profile || null;
    const cache = resp.cache || null;
    const curMonth = sum.currentMonth || null;
    const prevMonth = sum.previousMonth || null;

    const pill = document.getElementById('adminWebsiteStatusPill');
    if (pill) {
      pill.className = 'status-pill ok';
      pill.textContent = 'Backup Active';
    }

    const userFile = resp.fileName || fm.fileName || window.__YE2_USER_FILE__ || 'Your_Expenses_Backup.json';
    setText('metricBackupStatus', 'Valid Schema');
    setText('metricBackupSub', 'Profile & months verified');
    setText('infoFileName', userFile);
    setText('infoLastModified', fm.lastModifiedDisplay || 'Just now');
    setText('infoFileSize', fm.sizeFormatted || '0 B');

    // Reveal Download My Current Backup buttons & hide no-backup onboarding banner
    const dlTop = document.getElementById('downloadMyBackupBtn');
    const dlCard = document.getElementById('cardDownloadBackupBtn');
    const noDlHint = document.getElementById('cardNoDownloadHint');
    const onbWrap = document.getElementById('adminOnboardingWrap');
    if (dlTop) dlTop.style.display = '';
    if (dlCard) dlCard.style.display = '';
    if (noDlHint) noDlHint.style.display = 'none';
    if (onbWrap) onbWrap.style.display = 'none';

    const months = Number(sum.totalMonths) || 0;
    const entries = Number(sum.totalEntries) || 0;
    A.animateCounter(document.getElementById('detailTotalMonths'), months, false);
    A.animateCounter(document.getElementById('detailTotalEntries'), entries, false);

    if (curMonth) {
      A.animateCounter(document.getElementById('infoCurrentMonthSpend'), curMonth.total || 0, true);
      setText('infoCurrentMonthLabel', curMonth.label || 'Current Month');
    }

    const pName = (prof && prof.fullName) || 'User';
    setText('detailProfileName', pName);
    setText('navUserName', pName + ' • Admin');
    setText('detailAppVersion', 'v' + (meta.appVersion || '1.1'));
    setText('detailTotalSpend', A.formatINR(sum.totalExpenses || 0));
    if (prevMonth) {
      setText('detailPrevSpend', A.formatINR(prevMonth.total || 0));
    }

    if (cache) updateCacheMetrics(cache);
  }

  function updateCacheMetrics(cache) {
    if (!cache) return;
    const count = Number(cache.fileCount) || 0;
    setText('cacheFileCount', String(count));
    setText('cacheSizeFormatted', cache.sizeFormatted || '0 B');
    setText('cacheAssetToken', cache.assetVersion || '2.0');
    const cPill = document.getElementById('cacheStatusPill');
    if (cPill) {
      cPill.className = 'status-pill ok';
      cPill.textContent = count > 0 ? 'Cache Warm' : 'Clean';
    }
  }

  /* ------------------------------------------------------------------------
     Drag & Drop + Confirmation Modal + AJAX Progress Upload
     ------------------------------------------------------------------------ */
  function initUploader() {
    const form = document.getElementById('uploadForm');
    const fileInput = document.getElementById('backupFileInput');
    const dropzone = document.getElementById('dropzone');
    const preview = document.getElementById('filePreview');
    const clearBtn = document.getElementById('clearSelectedBtn');
    const submitBtn = document.getElementById('uploadSubmitBtn');
    const progressBox = document.getElementById('progressBox');
    const progressBar = document.getElementById('progressBar');
    const confirmBanner = document.getElementById('uploadConfirmBanner');

    const confirmModal = document.getElementById('uploadConfirmModal');
    const confirmDesc = document.getElementById('uploadConfirmDesc');
    const cancelConfirmBtn = document.getElementById('cancelUploadConfirmBtn');
    const proceedConfirmBtn = document.getElementById('proceedUploadConfirmBtn');

    if (!form || !fileInput || !dropzone) return;

    function setConfirmModal(open) {
      if (!confirmModal) return;
      confirmModal.classList.toggle('open', open);
      confirmModal.setAttribute('aria-hidden', open ? 'false' : 'true');
      document.body.style.overflow = open ? 'hidden' : '';
    }

    function clearSelection() {
      selectedFile = null;
      fileInput.value = '';
      if (preview) preview.classList.remove('visible');
      if (submitBtn) submitBtn.disabled = true;
    }

    function selectFile(file) {
      if (!file) return;
      const lower = (file.name || '').toLowerCase();
      if (!lower.endsWith('.json')) {
        A.showToast('Invalid File Type', 'Only .json backup files exported from Your Expenses are allowed.', 'error');
        clearSelection();
        return;
      }
      if (file.size <= 0) {
        A.showToast('Empty File', 'The selected JSON file is empty.', 'error');
        clearSelection();
        return;
      }
      if (file.size > MAX_BYTES) {
        A.showToast('File Too Large', 'Maximum allowed upload size is 12 MB.', 'error');
        clearSelection();
        return;
      }

      selectedFile = file;
      setText('selectedFileName', file.name);
      setText('selectedFileSize', formatBytes(file.size) + ' • Ready to validate & replace backup');
      if (preview) preview.classList.add('visible');
      if (confirmBanner) confirmBanner.classList.remove('visible');
      if (submitBtn) submitBtn.disabled = false;
    }

    dropzone.addEventListener('click', function () {
      if (!isUploading) fileInput.click();
    });

    dropzone.addEventListener('keydown', function (ev) {
      if ((ev.key === 'Enter' || ev.key === ' ') && !isUploading) {
        ev.preventDefault();
        fileInput.click();
      }
    });

    fileInput.addEventListener('change', function () {
      if (fileInput.files && fileInput.files[0]) selectFile(fileInput.files[0]);
    });

    ['dragenter', 'dragover'].forEach(function (evt) {
      dropzone.addEventListener(evt, function (ev) {
        ev.preventDefault();
        ev.stopPropagation();
        if (!isUploading) dropzone.classList.add('dragover');
      });
    });

    ['dragleave', 'drop'].forEach(function (evt) {
      dropzone.addEventListener(evt, function (ev) {
        ev.preventDefault();
        ev.stopPropagation();
        dropzone.classList.remove('dragover');
      });
    });

    dropzone.addEventListener('drop', function (ev) {
      if (isUploading) return;
      const files = ev.dataTransfer && ev.dataTransfer.files;
      if (files && files[0]) selectFile(files[0]);
    });

    if (clearBtn) {
      clearBtn.addEventListener('click', function () {
        if (!isUploading) clearSelection();
      });
    }

    function executeUpload() {
      if (isUploading || !selectedFile) return;
      const primaryUrl = window.__YE2_UPLOAD_URL__ || 'upload.php';

      isUploading = true;
      if (submitBtn) submitBtn.disabled = true;
      if (clearBtn) clearBtn.disabled = true;
      if (confirmBanner) confirmBanner.classList.remove('visible');
      if (progressBox) progressBox.classList.add('visible');
      if (progressBar) progressBar.style.width = '6%';
      setText('progressPct', '6%');
      setText('progressLabel', 'Uploading & validating JSON backup...');

      function sendUpload(targetUrl, allowRetry) {
        const fd = new FormData();
        fd.append('backup_file', selectedFile);

        const sep = targetUrl.indexOf('?') === -1 ? '?' : '&';
        const xhr = new XMLHttpRequest();
        xhr.open('POST', targetUrl + sep + '_t=' + Date.now(), true);
        xhr.withCredentials = true;
        xhr.setRequestHeader('Accept', 'application/json');

        xhr.upload.addEventListener('progress', function (e) {
          if (e.lengthComputable && e.total > 0) {
            const pct = Math.min(94, Math.max(8, Math.round((e.loaded / e.total) * 94)));
            if (progressBar) progressBar.style.width = pct + '%';
            setText('progressPct', pct + '%');
            if (pct >= 88) {
              setText('progressLabel', 'Validating schema & replacing Your_Expenses_Backup.json atomically...');
            }
          }
        });

        xhr.addEventListener('load', function () {
          isUploading = false;
          if (clearBtn) clearBtn.disabled = false;

          let resp = null;
          try {
            resp = JSON.parse(xhr.responseText);
          } catch (err) {
            resp = null;
          }

          if (xhr.status >= 200 && xhr.status < 300 && resp && resp.ok) {
            if (progressBar) progressBar.style.width = '100%';
            setText('progressPct', '100%');
            setText('progressLabel', 'Backup replaced — website updated!');
            updateAllMetrics(resp);

            if (confirmBanner) {
              const savedName = resp.fileName || (resp.fileMeta && resp.fileMeta.fileName) || window.__YE2_USER_FILE__ || 'Your_Expenses_Backup.json';
              confirmBanner.textContent =
                'Backup confirmed & saved as ' +
                savedName +
                ' (' +
                ((resp.fileMeta && resp.fileMeta.sizeFormatted) || '') +
                '). Both Modern & Classic websites are now live.';
              confirmBanner.classList.add('visible');
            }

            A.showToast('Upload Complete', resp.message || 'Personal backup updated.', 'success');
            clearSelection();
            window.setTimeout(function () {
              if (progressBox) progressBox.classList.remove('visible');
            }, 1800);
          } else {
            if (progressBar) progressBar.style.width = '0%';
            setText('progressPct', '0%');
            setText('progressLabel', 'Upload rejected — previous valid backup preserved.');
            if (submitBtn) submitBtn.disabled = !selectedFile;
            A.showToast(
              'Upload Rejected',
              (resp && resp.error) || 'Could not validate or save backup file (HTTP ' + xhr.status + ').',
              'error'
            );
          }
        });

        xhr.addEventListener('error', function () {
          if (allowRetry && targetUrl !== 'upload.php') {
            setText('progressLabel', 'Retrying upload connection...');
            sendUpload('upload.php', false);
            return;
          }
          isUploading = false;
          if (clearBtn) clearBtn.disabled = false;
          if (submitBtn) submitBtn.disabled = !selectedFile;
          if (progressBox) progressBox.classList.remove('visible');
          A.showToast('Network Error', 'Upload failed due to a connection error. Existing backup was preserved.', 'error');
        });

        xhr.send(fd);
      }

      sendUpload(primaryUrl, true);
    }

    form.addEventListener('submit', function (ev) {
      ev.preventDefault();
      if (isUploading || !selectedFile) return;
      if (confirmDesc) {
        const targetFile = window.__YE2_USER_FILE__ || 'Your_Expenses_Backup.json';
        confirmDesc.textContent =
          'Validate "' +
          selectedFile.name +
          '" (' +
          formatBytes(selectedFile.size) +
          ') and atomically save as ' +
          targetFile +
          ' for both Modern & Classic websites?';
      }
      setConfirmModal(true);
    });

    if (cancelConfirmBtn) {
      cancelConfirmBtn.addEventListener('click', function () {
        setConfirmModal(false);
      });
    }
    if (confirmModal) {
      confirmModal.addEventListener('click', function (ev) {
        if (ev.target === confirmModal) setConfirmModal(false);
      });
    }
    if (proceedConfirmBtn) {
      proceedConfirmBtn.addEventListener('click', function () {
        setConfirmModal(false);
        executeUpload();
      });
    }
  }

  /* ------------------------------------------------------------------------
     Safe Temporary Cache Management Modal & Animated Process
     ------------------------------------------------------------------------ */
  function initCacheCleaner() {
    const openBtn = document.getElementById('openCacheModalBtn');
    const modal = document.getElementById('cacheModal');
    const cancelBtn = document.getElementById('cancelCacheBtn');
    const confirmBtn = document.getElementById('confirmCacheBtn');
    const pulseBox = document.getElementById('cachePulseBox');

    if (!openBtn || !modal || !confirmBtn) return;

    function setOpen(open) {
      modal.classList.toggle('open', open);
      modal.setAttribute('aria-hidden', open ? 'false' : 'true');
      document.body.style.overflow = open ? 'hidden' : '';
    }

    openBtn.addEventListener('click', function () {
      if (!isClearingCache) setOpen(true);
    });

    if (cancelBtn) {
      cancelBtn.addEventListener('click', function () {
        if (!isClearingCache) setOpen(false);
      });
    }

    modal.addEventListener('click', function (ev) {
      if (ev.target === modal && !isClearingCache) setOpen(false);
    });

    document.addEventListener('keydown', function (ev) {
      if (ev.key === 'Escape' && modal.classList.contains('open') && !isClearingCache) {
        setOpen(false);
      }
    });

    confirmBtn.addEventListener('click', function () {
      if (isClearingCache) return;
      const url = window.__YE2_CLEAR_CACHE_URL__ || 'clear-cache.php';
      const sep = url.indexOf('?') === -1 ? '?' : '&';

      isClearingCache = true;
      confirmBtn.disabled = true;
      if (cancelBtn) cancelBtn.disabled = true;
      confirmBtn.textContent = 'Clearing...';
      setOpen(false);
      if (pulseBox) pulseBox.classList.add('visible');
      openBtn.disabled = true;

      fetch(url + sep + '_t=' + Date.now(), {
        method: 'POST',
        credentials: 'same-origin',
        cache: 'no-store',
        headers: { Accept: 'application/json' },
      })
        .then(function (res) { return res.json(); })
        .then(function (resp) {
          if (resp && resp.ok) {
            if (resp.cache) updateCacheMetrics(resp.cache);
            A.showToast(
              'Cache Cleared (' + (resp.deletedCount ?? 0) + ' removed)',
              resp.message || 'Temporary server cache cleared safely.',
              'success'
            );
          } else {
            A.showToast(
              'Cache Warning',
              (resp && resp.error) || 'Could not clear temporary cache files.',
              'error'
            );
          }
        })
        .catch(function () {
          A.showToast('Network Error', 'Unable to reach cache clearing endpoint.', 'error');
        })
        .finally(function () {
          isClearingCache = false;
          confirmBtn.disabled = false;
          if (cancelBtn) cancelBtn.disabled = false;
          confirmBtn.textContent = 'Yes, Clear Cache';
          openBtn.disabled = false;
          window.setTimeout(function () {
            if (pulseBox) pulseBox.classList.remove('visible');
          }, 450);
        });
    });
  }

  document.addEventListener('DOMContentLoaded', function () {
    A.initThemeToggle();
    A.initMobileNav();
    A.initParticles();
    A.bindTiltCards();
    A.bindMagneticButtons();
    initUploader();
    initCacheCleaner();
    A.runPageReveals();
  });
})();
