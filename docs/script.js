(() => {
  const screenshots = [
    {
      src: "assets/screenshots/explore-home.jpg",
      alt: "AriWall Explore Feed showing staggered wallpaper grid, All Sources switcher, resolution filter chips, and floating navigation bar",
      caption: "Explore Feed — True OLED 2-column staggered grid with source switcher and resolution filters."
    },
    {
      src: "assets/screenshots/categories.jpg",
      alt: "AriWall Smart Categories screen showing AMOLED and Dark hero card plus 4K, Portrait, Widescreen, and General Collection cards",
      caption: "Smart Categories — Local on-device grouping across AMOLED & Dark, 4K & Ultra HD, Portrait, and Widescreen."
    },
    {
      src: "assets/screenshots/settings-albums.jpg",
      alt: "AriWall Settings and Albums Manager showing Visual Vibes, D O M A, and Wallpaper Zone albums with toggles and sync controls",
      caption: "Albums & Settings — Manage preconfigured or custom Google Photos sources and Foreground Auto-Sync."
    }
  ];

  // Mobile menu toggle
  const navToggle = document.getElementById("nav-toggle");
  const navMenu = document.getElementById("nav-menu");
  if (navToggle && navMenu) {
    navToggle.addEventListener("click", () => {
      const open = navMenu.classList.toggle("is-open");
      navToggle.setAttribute("aria-expanded", String(open));
    });

    navMenu.querySelectorAll("a").forEach((link) => {
      link.addEventListener("click", () => {
        navMenu.classList.remove("is-open");
        navToggle.setAttribute("aria-expanded", "false");
      });
    });
  }

  // Copy SHA-256 fingerprint
  const copyBtn = document.getElementById("copy-sha-btn");
  if (copyBtn) {
    copyBtn.addEventListener("click", async () => {
      const sha = copyBtn.getAttribute("data-sha") || "";
      try {
        await navigator.clipboard.writeText(sha);
      } catch {
        const helper = document.createElement("textarea");
        helper.value = sha;
        helper.style.position = "fixed";
        helper.style.opacity = "0";
        document.body.appendChild(helper);
        helper.select();
        document.execCommand("copy");
        document.body.removeChild(helper);
      }
      const prev = copyBtn.textContent;
      copyBtn.textContent = "Copied";
      copyBtn.classList.add("copied");
      setTimeout(() => {
        copyBtn.textContent = prev || "Copy";
        copyBtn.classList.remove("copied");
      }, 1800);
    });
  }

  // Screenshot Lightbox
  const lightbox = document.getElementById("lightbox");
  const lightboxImg = document.getElementById("lightbox-img");
  const lightboxCaption = document.getElementById("lightbox-caption");
  const closeBtn = document.getElementById("lightbox-close");
  const prevBtn = document.getElementById("lightbox-prev");
  const nextBtn = document.getElementById("lightbox-next");
  let currentIndex = 0;

  function renderLightbox(index) {
    currentIndex = (index + screenshots.length) % screenshots.length;
    const item = screenshots[currentIndex];
    lightboxImg.src = item.src;
    lightboxImg.alt = item.alt;
    lightboxCaption.textContent = item.caption;
  }

  function openLightbox(index) {
    if (!lightbox) return;
    renderLightbox(index);
    lightbox.hidden = false;
    document.body.style.overflow = "hidden";
    closeBtn?.focus();
  }

  function closeLightbox() {
    if (!lightbox) return;
    lightbox.hidden = true;
    document.body.style.overflow = "";
  }

  document.querySelectorAll("[data-lightbox-index]").forEach((btn) => {
    btn.addEventListener("click", () => {
      const idx = Number(btn.getAttribute("data-lightbox-index"));
      openLightbox(Number.isFinite(idx) ? idx : 0);
    });
  });

  closeBtn?.addEventListener("click", closeLightbox);
  prevBtn?.addEventListener("click", () => renderLightbox(currentIndex - 1));
  nextBtn?.addEventListener("click", () => renderLightbox(currentIndex + 1));

  lightbox?.addEventListener("click", (e) => {
    if (e.target === lightbox) closeLightbox();
  });

  document.addEventListener("keydown", (e) => {
    if (!lightbox || lightbox.hidden) return;
    if (e.key === "Escape") closeLightbox();
    if (e.key === "ArrowLeft") renderLightbox(currentIndex - 1);
    if (e.key === "ArrowRight") renderLightbox(currentIndex + 1);
  });

  // Scroll reveal
  const reveals = document.querySelectorAll(".reveal");
  if ("IntersectionObserver" in window) {
    const observer = new IntersectionObserver(
      (entries, obs) => {
        entries.forEach((entry) => {
          if (entry.isIntersecting) {
            entry.target.classList.add("is-visible");
            obs.unobserve(entry.target);
          }
        });
      },
      { threshold: 0.12, rootMargin: "0px 0px -30px 0px" }
    );
    reveals.forEach((el) => observer.observe(el));
  } else {
    reveals.forEach((el) => el.classList.add("is-visible"));
  }
})();
