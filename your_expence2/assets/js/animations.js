/* ==========================================================================
   Your Expenses 2.0 — Dedicated Animation & Interaction Engine
   - Particle Starfield Canvas (mobile-scaled, pauses when hidden)
   - GSAP + ScrollTrigger Staggered Card & Section Reveals
   - Smooth Animated Number Counters
   - Subtle Magnetic Button & 3D Tilt Effects (Desktop Pointer)
   - Theme Toggle, Preloader Transition, Mobile Drawer & Active Nav Spy
   - Full prefers-reduced-motion Accessibility Support
   ========================================================================== */

(function (global) {
  'use strict';

  const prefersReduced =
    global.matchMedia && global.matchMedia('(prefers-reduced-motion: reduce)').matches;

  function escapeHtml(val) {
    return String(val ?? '')
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;')
      .replace(/'/g, '&#39;');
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
    global.setTimeout(function () {
      el.style.opacity = '0';
      el.style.transform = 'translateX(24px)';
      el.style.transition = 'opacity 240ms ease, transform 240ms ease';
      global.setTimeout(function () {
        if (el.parentNode) el.parentNode.removeChild(el);
      }, 260);
    }, 4200);
  }

  function animateCounter(el, target, isCurrency) {
    if (!el) return;
    const end = Number(target) || 0;
    if (prefersReduced) {
      el.textContent = isCurrency ? formatINR(end) : String(Math.round(end));
      return;
    }
    const duration = 900;
    const startTime = performance.now();
    function tick(now) {
      const t = Math.min(1, (now - startTime) / duration);
      const eased = 1 - Math.pow(1 - t, 3);
      const val = end * eased;
      el.textContent = isCurrency ? formatINR(val) : String(Math.round(val));
      if (t < 1) {
        requestAnimationFrame(tick);
      } else {
        el.textContent = isCurrency ? formatINR(end) : String(Math.round(end));
      }
    }
    requestAnimationFrame(tick);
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
      const dpr = Math.min(global.devicePixelRatio || 1, 2);
      width = global.innerWidth;
      height = global.innerHeight;
      canvas.width = Math.floor(width * dpr);
      canvas.height = Math.floor(height * dpr);
      ctx.setTransform(dpr, 0, 0, dpr, 0, 0);

      const count = width < 520 ? 18 : width < 1024 ? 32 : 48;
      particles = [];
      for (let i = 0; i < count; i++) {
        particles.push({
          x: Math.random() * width,
          y: Math.random() * height,
          vx: (Math.random() - 0.5) * 0.34,
          vy: (Math.random() - 0.5) * 0.34,
          r: Math.random() * 1.7 + 0.8,
          hue: i % 3 === 0 ? '139, 92, 246' : i % 3 === 1 ? '59, 130, 246' : '34, 211, 238',
        });
      }
    }

    function draw() {
      if (!document.hidden) {
        ctx.clearRect(0, 0, width, height);
        const isLight = document.documentElement.getAttribute('data-theme') === 'light';
        const maxDist = width < 640 ? 90 : 126;

        for (let i = 0; i < particles.length; i++) {
          const p = particles[i];
          p.x += p.vx;
          p.y += p.vy;
          if (p.x < 0 || p.x > width) p.vx *= -1;
          if (p.y < 0 || p.y > height) p.vy *= -1;

          ctx.beginPath();
          ctx.arc(p.x, p.y, p.r, 0, Math.PI * 2);
          ctx.fillStyle = 'rgba(' + p.hue + ',' + (isLight ? 0.32 : 0.62) + ')';
          ctx.fill();

          for (let j = i + 1; j < particles.length; j++) {
            const q = particles[j];
            const dx = p.x - q.x;
            const dy = p.y - q.y;
            const dist = Math.sqrt(dx * dx + dy * dy);
            if (dist < maxDist) {
              const alpha = (1 - dist / maxDist) * (isLight ? 0.09 : 0.17);
              ctx.beginPath();
              ctx.moveTo(p.x, p.y);
              ctx.lineTo(q.x, q.y);
              ctx.strokeStyle = 'rgba(56, 189, 248,' + alpha.toFixed(3) + ')';
              ctx.lineWidth = 0.75;
              ctx.stroke();
            }
          }
        }
      }
      rafId = requestAnimationFrame(draw);
    }

    resize();
    global.addEventListener('resize', resize, { passive: true });
    rafId = requestAnimationFrame(draw);
    global.addEventListener('beforeunload', function () {
      if (rafId) cancelAnimationFrame(rafId);
    });
  }

  function bindMagneticButtons() {
    if (prefersReduced || global.innerWidth < 900) return;
    document.querySelectorAll('.js-magnetic').forEach(function (btn) {
      if (btn.dataset.magBound === '1') return;
      btn.dataset.magBound = '1';
      btn.addEventListener('mousemove', function (ev) {
        const rect = btn.getBoundingClientRect();
        const x = (ev.clientX - rect.left - rect.width / 2) * 0.16;
        const y = (ev.clientY - rect.top - rect.height / 2) * 0.18;
        btn.style.transform = 'translate(' + x.toFixed(1) + 'px,' + y.toFixed(1) + 'px)';
      });
      btn.addEventListener('mouseleave', function () {
        btn.style.transform = '';
      });
    });
  }

  function bindTiltCards() {
    if (prefersReduced || global.innerWidth < 900) return;
    document.querySelectorAll('.js-tilt').forEach(function (card) {
      if (card.dataset.tiltBound === '1') return;
      card.dataset.tiltBound = '1';
      card.addEventListener('mousemove', function (ev) {
        const rect = card.getBoundingClientRect();
        const px = (ev.clientX - rect.left) / rect.width - 0.5;
        const py = (ev.clientY - rect.top) / rect.height - 0.5;
        card.style.transform =
          'perspective(820px) rotateX(' +
          (-py * 4.5).toFixed(2) +
          'deg) rotateY(' +
          (px * 5.5).toFixed(2) +
          'deg) translateY(-4px)';
      });
      card.addEventListener('mouseleave', function () {
        card.style.transform = '';
      });
    });
  }

  function runPageReveals() {
    document.body.classList.add('page-ready');
    if (prefersReduced || typeof global.gsap === 'undefined') return;
    const gsap = global.gsap;
    if (global.ScrollTrigger) {
      gsap.registerPlugin(global.ScrollTrigger);
    }

    const heroEls = document.querySelectorAll('.hero-copy > *');
    if (heroEls.length) {
      gsap.from(heroEls, {
        y: 22,
        opacity: 0,
        duration: 0.68,
        stagger: 0.08,
        ease: 'power3.out',
        clearProps: 'transform,opacity',
      });
    }

    const heroVisual = document.querySelector('.hero-visual');
    if (heroVisual) {
      gsap.from(heroVisual, {
        scale: 0.9,
        opacity: 0,
        duration: 0.8,
        ease: 'power3.out',
        clearProps: 'transform,opacity',
      });
    }

    gsap.utils.toArray('[data-reveal]').forEach(function (el, idx) {
      gsap.from(el, {
        y: 22,
        opacity: 0,
        duration: 0.62,
        delay: Math.min((idx % 5) * 0.06, 0.24),
        ease: 'power2.out',
        clearProps: 'transform,opacity',
        scrollTrigger: global.ScrollTrigger
          ? {
              trigger: el,
              start: 'top 92%',
              once: true,
            }
          : undefined,
      });
    });
  }

  function syncThemeIcons(theme) {
    const sun = document.getElementById('themeIconSun');
    const moon = document.getElementById('themeIconMoon');
    if (sun && moon) {
      sun.style.display = theme === 'dark' ? 'block' : 'none';
      moon.style.display = theme === 'light' ? 'block' : 'none';
    }
    const metaTheme = document.querySelector('meta[name="theme-color"]');
    if (metaTheme) {
      metaTheme.setAttribute('content', theme === 'dark' ? '#050816' : '#f2f5ff');
    }
  }

  function initThemeToggle(onThemeChange) {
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
      if (typeof onThemeChange === 'function') {
        onThemeChange(next);
      }
    });
  }

  function initMobileNav() {
    const toggle = document.getElementById('mobileMenuBtn');
    const drawer = document.getElementById('mobileDrawer');
    if (toggle && drawer) {
      function setOpen(open) {
        drawer.classList.toggle('open', open);
        toggle.setAttribute('aria-expanded', open ? 'true' : 'false');
      }
      toggle.addEventListener('click', function () {
        setOpen(!drawer.classList.contains('open'));
      });
      drawer.querySelectorAll('a').forEach(function (link) {
        link.addEventListener('click', function () {
          setOpen(false);
        });
      });
      document.addEventListener('click', function (ev) {
        if (
          drawer.classList.contains('open') &&
          !drawer.contains(ev.target) &&
          !toggle.contains(ev.target)
        ) {
          setOpen(false);
        }
      });
    }

    // Active section highlight for desktop & mobile bottom nav
    const sections = ['dashboard', 'months', 'reports', 'about']
      .map(function (id) { return document.getElementById(id); })
      .filter(Boolean);
    if (!sections.length) return;

    function updateActiveNav() {
      const scrollY = global.scrollY + 140;
      let currentId = sections[0].id;
      for (let i = 0; i < sections.length; i++) {
        if (sections[i].offsetTop <= scrollY) {
          currentId = sections[i].id;
        }
      }
      document.querySelectorAll('.nav-link[href^="#"], .bottom-nav-item[href^="#"]').forEach(function (a) {
        a.classList.toggle('active', a.getAttribute('href') === '#' + currentId);
      });
    }

    global.addEventListener('scroll', updateActiveNav, { passive: true });
    updateActiveNav();
  }

  function hidePreloader() {
    const pre = document.getElementById('preloader');
    if (!pre) return;
    global.setTimeout(function () {
      pre.classList.add('done');
    }, prefersReduced ? 0 : 280);
  }

  global.YE2Anim = {
    prefersReduced: prefersReduced,
    escapeHtml: escapeHtml,
    formatINR: formatINR,
    showToast: showToast,
    animateCounter: animateCounter,
    initParticles: initParticles,
    bindMagneticButtons: bindMagneticButtons,
    bindTiltCards: bindTiltCards,
    runPageReveals: runPageReveals,
    initThemeToggle: initThemeToggle,
    initMobileNav: initMobileNav,
    hidePreloader: hidePreloader,
  };
})(window);
