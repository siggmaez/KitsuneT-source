// Runs in <head>, before the page is painted: if the visitor came through the curtain (or this is the first
// visit of the session), the page starts covered, so the cover can lift instead of the page flashing.
(function () {
  try {
    var first = !sessionStorage.getItem("kitsu-seen");
    if (first || sessionStorage.getItem("kitsu-curtain")) document.documentElement.classList.add("curtain-in");
    if (first) document.documentElement.classList.add("first");
  } catch (e) { /* storage refused: no curtain */ }
})();
