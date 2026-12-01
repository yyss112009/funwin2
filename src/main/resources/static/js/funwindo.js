// FunWindo.com Interactive UI, Animations, Countdown & Analytics
document.addEventListener("DOMContentLoaded", () => {
  initHeroParticles();
  initCountdown();
  initScrollReveal();
  initFaqAccordions();
  initMobileNav();
});

function initMobileNav() {
  const btn = document.getElementById("mobileMenuBtn");
  const nav = document.getElementById("mainNav");
  if (btn && nav) {
    btn.addEventListener("click", () => nav.classList.toggle("mobile-open"));
  }
}

function initScrollReveal() {
  const els = document.querySelectorAll(".reveal");
  if (!("IntersectionObserver" in window)) {
    els.forEach(el => el.classList.add("visible"));
    return;
  }
  const io = new IntersectionObserver((entries) => {
    entries.forEach((entry) => {
      if (entry.isIntersecting) {
        entry.target.classList.add("visible");
        io.unobserve(entry.target);
      }
    });
  }, { threshold: 0.08 });
  els.forEach(el => io.observe(el));
}

function initHeroParticles() {
  const canvas = document.getElementById("heroParticles");
  if (!canvas) return;
  const ctx = canvas.getContext("2d");
  let w, h;
  const particles = [];
  const colors = ["#F6D365", "#F97316", "#38BDF8", "#FFFFFF"];

  function resize() {
    w = canvas.width = canvas.offsetWidth;
    h = canvas.height = canvas.offsetHeight;
  }
  resize();
  window.addEventListener("resize", resize);

  for (let i = 0; i < 42; i++) {
    particles.push({
      x: Math.random() * w,
      y: Math.random() * h,
      r: Math.random() * 2.4 + 0.8,
      dx: (Math.random() - 0.5) * 0.35,
      dy: -Math.random() * 0.5 - 0.15,
      color: colors[i % colors.length],
      alpha: Math.random() * 0.65 + 0.2
    });
  }

  function draw() {
    ctx.clearRect(0, 0, w, h);
    for (const p of particles) {
      ctx.beginPath();
      ctx.arc(p.x, p.y, p.r, 0, Math.PI * 2);
      ctx.fillStyle = p.color;
      ctx.globalAlpha = p.alpha;
      ctx.fill();
      p.x += p.dx;
      p.y += p.dy;
      if (p.y < -10) { p.y = h + 10; p.x = Math.random() * w; }
      if (p.x < -10) p.x = w + 10;
      if (p.x > w + 10) p.x = -10;
    }
    requestAnimationFrame(draw);
  }
  draw();
}

function initCountdown() {
  const dEl = document.getElementById("cdDays");
  const hEl = document.getElementById("cdHours");
  const mEl = document.getElementById("cdMins");
  const sEl = document.getElementById("cdSecs");
  if (!dEl) return;

  const target = new Date("2026-12-31T23:59:59+05:30").getTime();
  function tick() {
    const diff = Math.max(0, target - Date.now());
    const days = Math.floor(diff / (1000 * 60 * 60 * 24));
    const hours = Math.floor((diff / (1000 * 60 * 60)) % 24);
    const mins = Math.floor((diff / (1000 * 60)) % 60);
    const secs = Math.floor((diff / 1000) % 60);
    dEl.textContent = String(days).padStart(2, "0");
    hEl.textContent = String(hours).padStart(2, "0");
    mEl.textContent = String(mins).padStart(2, "0");
    sEl.textContent = String(secs).padStart(2, "0");
  }
  tick();
  setInterval(tick, 1000);
}

function initFaqAccordions() {
  document.querySelectorAll(".faq-q").forEach(btn => {
    btn.addEventListener("click", () => {
      const item = btn.closest(".faq-item");
      item.classList.toggle("open");
    });
  });
}

function showToast(msg) {
  let toast = document.getElementById("fwToast");
  if (!toast) {
    toast = document.createElement("div");
    toast.id = "fwToast";
    toast.className = "fw-toast";
    document.body.appendChild(toast);
  }
  toast.textContent = msg;
  toast.classList.add("show");
  setTimeout(() => toast.classList.remove("show"), 3200);
}

function fwTrack(eventName, listingId, ticketType, campaignSource, orderReference) {
  try {
    fetch("/api/analytics/track", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ eventName, listingId, ticketType, campaignSource, orderReference })
    });
  } catch (e) { /* non-blocking */ }
}

function fwShareEvent(title, url, listingId) {
  fwTrack("share_click", listingId, null, "share_button", null);
  if (navigator.share) {
    navigator.share({ title, text: "Check out " + title + " on FunWindo.com!", url })
      .catch(() => copyShareLink(url));
  } else {
    copyShareLink(url);
  }
}

function copyShareLink(url) {
  if (navigator.clipboard) {
    navigator.clipboard.writeText(url).then(() => showToast("Shareable event link copied!"));
  } else {
    showToast("Event link: " + url);
  }
}

function stepTicketQty(inputId, delta, maxVal) {
  const input = document.getElementById(inputId);
  if (!input) return;
  let val = parseInt(input.value || "0", 10) + delta;
  val = Math.max(0, Math.min(maxVal, val));
  input.value = val;
  input.dispatchEvent(new Event("change"));
}
