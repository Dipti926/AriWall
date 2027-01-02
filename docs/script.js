// Navigation pill: one highlight that glides to the section being read, as in the app.
const pill = document.querySelector(".pill");
const highlight = pill.querySelector(".pill-highlight");
const links = [...pill.querySelectorAll("a")];
const sections = links.map((link) => document.querySelector(link.hash));
let current = null;

function select(link) {
  current = link;
  links.forEach((item) => (item === link ? item.setAttribute("aria-current", "true") : item.removeAttribute("aria-current")));
  highlight.style.opacity = link ? 1 : 0;
  if (!link) return;
  highlight.style.width = `${link.offsetWidth}px`;
  highlight.style.transform = `translateX(${link.offsetLeft}px)`;
}

function update() {
  const line = innerHeight * 0.45;
  const index = sections.findLastIndex((section) => section.getBoundingClientRect().top < line);
  const link = links[index] ?? null;
  if (link !== current) select(link);
}
addEventListener("scroll", update, { passive: true });
addEventListener("resize", () => select(current));
document.fonts?.ready.then(() => select(current));
update();
links.forEach((link) => link.addEventListener("click", () => navigator.vibrate?.(8)));

// Screenshot viewer
const viewer = document.getElementById("viewer");
const viewerImage = viewer.querySelector("img");
document.querySelectorAll("[data-shot]").forEach((button) => {
  button.addEventListener("click", () => {
    const image = button.querySelector("img");
    viewerImage.src = image.src;
    viewerImage.alt = image.alt;
    viewer.showModal();
  });
});
viewer.addEventListener("click", (event) => event.target !== viewerImage && viewer.close());

// Copy certificate fingerprint
const copy = document.getElementById("copy");
copy.addEventListener("click", async () => {
  const code = document.getElementById("sha");
  try {
    await navigator.clipboard.writeText(code.textContent);
    copy.textContent = "Copied";
  } catch {
    getSelection().selectAllChildren(code);
    copy.textContent = "Selected, press copy";
  }
  setTimeout(() => (copy.textContent = "Copy fingerprint"), 2000);
});

// The page ships with working links; this moves them to the newest release when there is one.
fetch("https://api.github.com/repos/Dipti926/AriWall/releases/latest")
  .then((response) => (response.ok ? response.json() : Promise.reject()))
  .then((release) => {
    const apk = release.assets.find((asset) => asset.name.endsWith(".apk"));
    if (!apk) return;
    const set = (selector, change) => document.querySelectorAll(selector).forEach(change);
    set("[data-apk]", (link) => (link.href = apk.browser_download_url));
    set("[data-notes]", (link) => (link.href = release.html_url));
    set("[data-version]", (label) => (label.textContent = release.tag_name));
    set("[data-size]", (label) => (label.textContent = `${(apk.size / 1e6).toFixed(1)} MB`));
  })
  .catch(() => {});
