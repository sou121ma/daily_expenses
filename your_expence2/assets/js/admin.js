/* ==========================================================================
   Your Expenses 2.0 — Password-Free Admin Panel AJAX Controller
   - Drag & Drop + Manual JSON File Upload (max 12 MB)
   - Animated XMLHttpRequest Progress Bar & Atomic Live UI Refresh
   - Safe Temporary Cache Cleaner with Confirmation Modal & Deleted Count
   - Futuristic Particle Canvas + Theme Toggle + Mobile Drawer
   ========================================================================== */

(function () {
  'use strict';

  const MAX_BYTES = Number(window.__YE2_MAX_BYTES__) || 12 * 1024 * 1024;
  const prefersReduced =
    window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches;

  let selectedFile = null;
  let isUploading = false;
  let isClearingCache = false;

  /* ------------------------------------------------------------------------
     Helpers
     ------------------------------------------------------------------------ */
  function escapeHtml(val) {
    return String(val ?? '')
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;')
      .replace(/'/g, '&#39;');
  }

  function formatBytes(bytes) {
    const b = Number(bytes) || 0;
    if (b <= 0) return '0 B';
    const units = ['B', 'KB', 'MB', 'GB'];
    const idx = Math.min(Math.floor(Math.log(b) / Math.log(1024)), units.length - 1);
    const val = b / Math.pow(1024, idx);
    return (idx === 0 ? String(b) : val.toFixed(2)) + ' ' + units[idx];
  }

  function formatINR(num) {
    const n = Number(num) || 0;
    const isInt = Math.abs(n - Math.round(n)) < 0.005;
    try {
      return (
        '₹' +
        n.toLocaleString('en-IN', {
          minimumFractionDigits: isInt ? 0 : 2,
          maximumFractionDigits: 2,
        })
      );
    } catch (e) {
      return '₹' + (isInt ? Math.round(n) : n.toFixed(2));
    }
  }

  function showToast(title, message, type) {
    const stack = document.getElementById('toastStack');
    if (!stack) return;
    const el = document.createElement('div');
    el.className = 'toast ' + (type || 'info');
    el.innerHTML =
      '<h5>' + escapeHtml(title) + '</h5><p>' + escapeHtml(message) + '</p>';
    stack.appendChild(el);
    window.setTimeout(function () {
      el.style.opacity = '0';
      el.style.transform = 'translateX(24px)';
      el.style.transition = 'opacity 240ms ease, transform 240ms ease';
      window.setTimeout(function () {
        if (el.parentNode) el.parentNode.removeChild(el);
      }, 260);
    }, 4500);
  }

  function setText(id, text) {
    const el = document.getElementById(id);
    if (el) el.textContent = text;
  }

  /* ------------------------------------------------------------------------
     Theme, Mobile Menu & Particles
     ------------------------------------------------------------------------ */
  function syncThemeIcons(theme) {
    const sun = document.getElementById('themeIconSun');
    const moon = document.getElementById('themeIconMoon');
    if (sun && moon) {
      sun.style.display = theme === 'dark' ? 'block' : 'none';
      moon.style.display = theme === 'light' ? 'block' : 'none';
    }
  }

  function initThemeToggle() {
    const btn = document.getElementById('themeToggle');
    syncThemeIcons(document.documentElement.getAttribute('data-theme') || 'dark');
    if (!btn) return;
    btn.addEventListener('click', function () {
      const next =
        document.documentElement.getAttribute('data-theme') === 'light' ? 'dark' : 'light';
      document.documentElement.setAttribute('data-theme', next);
      try {
        localStorage.setItem('ye2_theme', next);
      } catch (e) {}
      syncThemeIcons(next);
    });
  }

  function initMobileMenu() {
    const toggle = document.getElementById('mobileMenuBtn');
    const drawer = document.getElementById('mobileDrawer');
    if (!toggle || !drawer) return;
    toggle.addEventListener('click', function () {
      const open = !drawer.classList.contains('open');
      drawer.classList.toggle('open', open);
      toggle.setAttribute('aria-expanded', open ? 'true' : 'false');
    });
    document.addEventListener('click', function (ev) {
      if (
        drawer.classList.contains('open') &&
        !drawer.contains(ev.target) &&
        !toggle.contains(ev.target)
      ) {
        drawer.classList.remove('open');
        toggle.setAttribute('aria-expanded', 'false');
      }
    });
  }

  function initParticles() {
    if (prefersReduced) return;
    const canvas = document.getElementById('bgParticles');
    if (!canvas || !canvas.getContext) return;
    const ctx = canvas.getContext('2d');
    if (!ctx) return;

    let width = 0;
    let height = 0;
    let particles = [];
    let rafId = null;

    function resize() {
      const dpr = Math.min(window.devicePixelRatio || 1, 2);
      width = window.innerWidth;
      height = window.innerHeight;
      canvas.width = Math.floor(width * dpr);
      canvas.height = Math.floor(height * dpr);
      ctx.setTransform(dpr, 0, 0, dpr, 0, 0);

      const count = width < 640 ? 18 : 34;
      particles = [];
      for (let i = 0; i < count; i++) {
        particles.push({
          x: Math.random() * width,
          y: Math.random() * height,
          vx: (Math.random() - 0.5) * 0.3,
          vy: (Math.random() - 0.5) * 0.3,
          r: Math.random() * 1.6 + 0.8,
          hue: i % 2 === 0 ? '139, 92, 246' : '34, 211, 238',
        });
      }
    }

    function draw() {
      if (!document.hidden) {
        ctx.clearRect(0, 0, width, height);
        const isLight = document.documentElement.getAttribute('data-theme') === 'light';
        for (let i = 0; i < particles.length; i++) {
          const p = particles[i];
          p.x += p.vx;
          p.y += p.vy;
          if (p.x < 0 || p.x > width) p.vx *= -1;
          if (p.y < 0 || p.y > height) p.vy *= -1;
          ctx.beginPath();
          ctx.arc(p.x, p.y, p.r, 0, Math.PI * 2);
          ctx.fillStyle = 'rgba(' + p.hue + ',' + (isLight ? 0.3 : 0.6) + ')';
          ctx.fill();
        }
      }
      rafId = requestAnimationFrame(draw);
    }

    resize();
    window.addEventListener('resize', resize, { passive: true });
    rafId = requestAnimationFrame(draw);
    window.addEventListener('beforeunload', function () {
      if (rafId) cancelAnimationFrame(rafId);
    });
  }

  /* ------------------------------------------------------------------------
     Live Metrics Refresh Helpers
     ------------------------------------------------------------------------ */
  function updateBackupCards(resp) {
    const fm = resp.fileMeta || {};
    const sum = resp.summary || {};
    const meta = resp.meta || {};
    const prof = resp.profile || null;
    const cache = resp.cache || null;

    const pill = document.getElementById('adminStatusPill');
    if (pill) {
      pill.className = 'status-pill ok';
      pill.textContent = 'Backup Valid & Active';
    }

    setText('infoFileName', fm.fileName || 'Your_Expenses_Backup.json');
    setText('infoStatusText', 'Active fixed backup file');
    setText('infoFileSize', fm.sizeFormatted || '0 B');
    setText('infoLastModified', fm.lastModifiedDisplay || 'Just now');

    const months = Number(sum.totalMonths) || 0;
    const entries = Number(sum.totalEntries) || 0;
    setText('infoMonthsEntries', months + 'm • ' + entries + 'd');
    setText('infoTotalMonthsDetail', months + ' Months, ' + entries + ' Daily Entries');

    const pName = (prof && prof.fullName) || 'User';
    setText('detailProfileName', pName);
    setText('navUserName', pName + ' • Admin');
    setText('detailAppVersion', 'v' + (meta.appVersion || '1.1'));
    setText('detailTotalMonths', String(months));
    setText('detailTotalEntries', String(entries));
    setText('detailTotalSpend', formatINR(sum.totalExpenses || 0));

    if (cache) {
      updateCacheCards(cache);
    }
  }

  function updateCacheCards(cache) {
    if (!cache) return;
    setText('cacheFileCount', String(cache.fileCount ?? 0));
    setText('cacheSizeFormatted', cache.sizeFormatted || '0 B');
    setText('cacheAssetToken', cache.assetVersion || '2.0');
  }

  /* ------------------------------------------------------------------------
     File Selection & AJAX Upload with Progress Bar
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
    const progressPct = document.getElementById('progressPct');
    const progressLabel = document.getElementById('progressLabel');

    if (!form || !fileInput || !dropzone) return;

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
        showToast('Invalid File Type', 'Only .json backup files exported from Your Expenses are allowed.', 'error');
        clearSelection();
        return;
      }
      if (file.size <= 0) {
        showToast('Empty File', 'The selected JSON file is empty.', 'error');
        clearSelection();
        return;
      }
      if (file.size > MAX_BYTES) {
        showToast('File Too Large', 'Maximum allowed upload size is 12 MB.', 'error');
        clearSelection();
        return;
      }

      selectedFile = file;
      setText('selectedFileName', file.name);
      setText('selectedFileSize', formatBytes(file.size) + ' • Ready to validate & upload');
      if (preview) preview.classList.add('visible');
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
      if (fileInput.files && fileInput.files[0]) {
        selectFile(fileInput.files[0]);
      }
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
      if (files && files[0]) {
        selectFile(files[0]);
      }
    });

    if (clearBtn) {
      clearBtn.addEventListener('click', function () {
        if (!isUploading) clearSelection();
      });
    }

    form.addEventListener('submit', function (ev) {
      ev.preventDefault();
      if (isUploading || !selectedFile) return;

      const uploadUrl = window.__YE2_UPLOAD_URL__ || 'upload.php';

      isUploading = true;
      if (submitBtn) submitBtn.disabled = true;
      if (clearBtn) clearBtn.disabled = true;
      if (progressBox) progressBox.classList.add('visible');
      if (progressBar) progressBar.style.width = '6%';
      setText('progressPct', '6%');
      setText('progressLabel', 'Uploading & validating JSON...');

      function sendUpload(targetUrl, allowRetry) {
        const fd = new FormData();
        fd.append('backup_file', selectedFile);

        const sep = targetUrl.indexOf('?') === -1 ? '?' : '&';
        const finalUrl = targetUrl + sep + '_t=' + Date.now();

        const xhr = new XMLHttpRequest();
        xhr.open('POST', finalUrl, true);
        xhr.withCredentials = true;
        xhr.setRequestHeader('Accept', 'application/json');

        xhr.upload.addEventListener('progress', function (e) {
          if (e.lengthComputable && e.total > 0) {
            const pct = Math.min(95, Math.max(8, Math.round((e.loaded / e.total) * 95)));
            if (progressBar) progressBar.style.width = pct + '%';
            setText('progressPct', pct + '%');
            if (pct >= 90) {
              setText('progressLabel', 'Validating schema & replacing backup atomically...');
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
            setText('progressLabel', 'Upload complete — live website updated!');
            updateBackupCards(resp);
            showToast('Backup Updated', resp.message || 'Your_Expenses_Backup.json replaced successfully.', 'success');
            clearSelection();
            window.setTimeout(function () {
              if (progressBox) progressBox.classList.remove('visible');
            }, 1600);
          } else {
            if (progressBar) progressBar.style.width = '0%';
            setText('progressPct', '0%');
            setText('progressLabel', 'Upload rejected — existing backup preserved.');
            if (submitBtn) submitBtn.disabled = !selectedFile;
            showToast(
              'Upload Failed',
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
          showToast('Network Error', 'Upload failed due to a connection error. Existing backup was preserved.', 'error');
        });

        xhr.send(fd);
      }

      sendUpload(uploadUrl, true);
    });
  }

  /* ------------------------------------------------------------------------
     Clear Temporary Cache Modal & AJAX Handler
     ------------------------------------------------------------------------ */
  function initCacheCleaner() {
    const openBtn = document.getElementById('openCacheModalBtn');
    const modal = document.getElementById('cacheModal');
    const cancelBtn = document.getElementById('cancelCacheBtn');
    const confirmBtn = document.getElementById('confirmCacheBtn');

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

      fetch(url + sep + '_t=' + Date.now(), {
        method: 'POST',
        credentials: 'same-origin',
        cache: 'no-store',
        headers: { Accept: 'application/json' },
      })
        .then(function (res) {
          return res.json();
        })
        .then(function (resp) {
          setOpen(false);
          if (resp && resp.ok) {
            if (resp.cache) updateCacheCards(resp.cache);
            showToast(
              'Cache Cleared (' + (resp.deletedCount ?? 0) + ' deleted)',
              resp.message || 'Temporary cache cleared safely.',
              'success'
            );
          } else {
            showToast(
              'Cache Clear Warning',
              (resp && resp.error) || 'Could not clear temporary cache.',
              'error'
            );
          }
        })
        .catch(function () {
          setOpen(false);
          showToast('Network Error', 'Unable to reach cache clearing endpoint.', 'error');
        })
        .finally(function () {
          isClearingCache = false;
          confirmBtn.disabled = false;
          if (cancelBtn) cancelBtn.disabled = false;
          confirmBtn.textContent = 'Yes, Clear Cache';
        });
    });
  }

  /* ------------------------------------------------------------------------
     Entrance Animations & Boot
     ------------------------------------------------------------------------ */
  function runAdminEntrance() {
    if (prefersReduced || typeof window.gsap === 'undefined') return;
    window.gsap.from('[data-reveal]', {
      y: 20,
      opacity: 0,
      duration: 0.6,
      stagger: 0.06,
      ease: 'power2.out',
      clearProps: 'transform,opacity',
    });
  }

  document.addEventListener('DOMContentLoaded', function () {
    initThemeToggle();
    initMobileMenu();
    initParticles();
    initUploader();
    initCacheCleaner();
    runAdminEntrance();
  });
})();
