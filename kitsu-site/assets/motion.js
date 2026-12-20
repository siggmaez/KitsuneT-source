"use strict";
// Motion of the site: smooth scrolling, soft reveals, and the curtain that sweeps between pages.
// Everything here is decoration: with reduced motion asked for, or if anything fails, the page works as it is.
(function () {
  var reduce = matchMedia("(prefers-reduced-motion: reduce)").matches;
  var root = document.documentElement;
  var ease = function (t) { return 1 - Math.pow(1 - t, 4); }; // easeOutQuart

  // ---------------------------------------------------------------- the curtain
  var curtain = document.createElement("div");
  curtain.id = "curtain";
  var word = document.createElement("div");
  var b = document.createElement("b");
  b.textContent = "KitsuSite";
  word.append(b, document.createElement("i"));
  curtain.append(word);
  document.body.append(curtain);

  var lifted = false;
  function lift() {
    if (lifted) return;
    lifted = true;
    root.classList.add("curtain-go");
    try { sessionStorage.removeItem("kitsu-curtain"); sessionStorage.setItem("kitsu-seen", "1"); } catch (e) { /* ignore */ }
    if (!root.classList.contains("curtain-in")) return reveal();
    // from the covered state the curtain slides up and away
    requestAnimationFrame(function () {
      curtain.classList.add("leaving");
      root.classList.remove("curtain-in");
      curtain.addEventListener("transitionend", function () { curtain.classList.remove("leaving"); curtain.style.transition = "none"; curtain.style.transform = "translateY(101%)"; requestAnimationFrame(function () { curtain.style.transition = ""; curtain.style.transform = ""; }); }, { once: true });
      setTimeout(reveal, root.classList.contains("first") ? 450 : 250);
    });
  }

  function go(url) {
    if (reduce) { location.href = url; return; }
    try { sessionStorage.setItem("kitsu-curtain", "1"); } catch (e) { /* ignore */ }
    curtain.classList.add("covering");
    setTimeout(function () { location.href = url; }, 620);
  }

  document.addEventListener("click", function (e) {
    var a = e.target.closest && e.target.closest("a[href]");
    if (!a || e.defaultPrevented || e.button || e.metaKey || e.ctrlKey || e.shiftKey || e.altKey) return;
    if (a.target || a.hasAttribute("download")) return;
    var u = new URL(a.href, location.href);
    if (u.origin !== location.origin) return;
    if (u.pathname === location.pathname && u.search === location.search) return; // a jump inside the page
    e.preventDefault();
    go(u.href);
  });
  // coming back with the browser's back button must not show a covered page
  addEventListener("pageshow", function (e) { if (e.persisted) { curtain.classList.remove("covering"); root.classList.remove("curtain-in"); reveal(); } });

  // ---------------------------------------------------------------- soft reveals
  var seen = new WeakSet();
  function tag() {
    var picks = document.querySelectorAll("main h1, main h2, main p, main .card, main .hero, main .steps li, main details, main pre, main .notice, main .chips");
    picks.forEach(function (el) { if (!el.classList.contains("rv") && !seen.has(el)) { el.classList.add("rv"); } });
  }
  var io = null, revealed = false;
  function show(el, delay) {
    if (seen.has(el)) return;
    seen.add(el);
    var start = null, ms = 900;
    setTimeout(function () {
      function step(t) {
        if (start === null) start = t;
        var k = Math.min(1, (t - start) / ms);
        el.style.setProperty("--rv", ease(k));
        if (k < 1) requestAnimationFrame(step); else { el.classList.add("done"); el.style.removeProperty("--rv"); }
      }
      requestAnimationFrame(step);
    }, delay);
  }
  function watch() {
    tag();
    if (reduce || !("IntersectionObserver" in window)) return;
    io = io || new IntersectionObserver(function (entries) {
      var batch = entries.filter(function (x) { return x.isIntersecting; });
      batch.forEach(function (x, i) { io.unobserve(x.target); show(x.target, i * 70); });
    }, { rootMargin: "0px 0px -8% 0px", threshold: 0.05 });
    document.querySelectorAll(".rv").forEach(function (el) { if (!seen.has(el)) io.observe(el); });
  }
  function reveal() {
    if (revealed) return;
    revealed = true;
    watch();
  }
  // pages fill themselves from the server after loading: whatever appears later is revealed too
  new MutationObserver(function () { if (revealed) watch(); }).observe(document.querySelector("main"), { childList: true, subtree: true });

  // ---------------------------------------------------------------- smooth scrolling
  var fine = matchMedia("(hover: hover) and (pointer: fine)").matches;
  if (!reduce && fine) {
    var target = scrollY, current = scrollY, running = false;
    var max = function () { return document.documentElement.scrollHeight - innerHeight; };
    function tick() {
      current += (target - current) * 0.12;
      if (Math.abs(target - current) < 0.4) { current = target; running = false; }
      scrollTo(0, current);
      if (running) requestAnimationFrame(tick);
    }
    addEventListener("wheel", function (e) {
      if (e.ctrlKey || e.defaultPrevented) return;
      // inner scrollers (code blocks, wide tables) keep their own scrolling
      for (var el = e.target; el && el !== document.body; el = el.parentElement) {
        var s = getComputedStyle(el);
        if (/(auto|scroll)/.test(s.overflowY) && el.scrollHeight > el.clientHeight) return;
      }
      e.preventDefault();
      if (!running) { current = scrollY; target = scrollY; }
      var d = e.deltaMode === 1 ? e.deltaY * 32 : e.deltaY;
      target = Math.max(0, Math.min(max(), target + d));
      if (!running) { running = true; requestAnimationFrame(tick); }
    }, { passive: false });
    // the keyboard and the scrollbar move the page themselves: the glide starts from where it went
    addEventListener("scroll", function () { if (!running) { current = target = scrollY; } }, { passive: true });
  }

  if (document.readyState === "complete") lift(); else addEventListener("load", lift);
  setTimeout(lift, 4000); // never stay covered if something is slow
})();
