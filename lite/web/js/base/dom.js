/* What the page itself is missing in the WebView of Android 4.4 (the language's own gaps are filled by core-js). */
(function () {
  'use strict';
  var E = Element.prototype;
  if (!E.matches) E.matches = E.webkitMatchesSelector;
  if (!E.closest) E.closest = function (s) { var e = this; while (e && e.nodeType === 1) { if (e.matches(s)) return e; e = e.parentNode; } return null; };
  if (!E.remove) E.remove = function () { if (this.parentNode) this.parentNode.removeChild(this); };
  if (!NodeList.prototype.forEach) NodeList.prototype.forEach = Array.prototype.forEach;

  // {block: 'nearest'} is read here as "yes, to the top"
  var into = E.scrollIntoView;
  E.scrollIntoView = function (o) { if (o && typeof o === 'object' && o.block !== 'start') this.scrollIntoViewIfNeeded(o.block === 'center'); else into.call(this, o === undefined ? true : !!o); };

  // the keypad: names of keys instead of numbers
  if (!('key' in KeyboardEvent.prototype)) {
    var K = { 8: 'Backspace', 9: 'Tab', 13: 'Enter', 27: 'Escape', 37: 'ArrowLeft', 38: 'ArrowUp', 39: 'ArrowRight', 40: 'ArrowDown' };
    Object.defineProperty(KeyboardEvent.prototype, 'key', { get: function () { return K[this.keyCode] || 'Unidentified'; } });
  }
  // the names with "webkit" in front
  var S = CSSStyleDeclaration.prototype;
  [['transform', 'webkitTransform'], ['animationDuration', 'webkitAnimationDuration'], ['animation', 'webkitAnimation'], ['animationPlayState', 'webkitAnimationPlayState']].forEach(function (p) {
    if (p[0] in document.documentElement.style) return;
    Object.defineProperty(S, p[0], { get: function () { return this[p[1]]; }, set: function (v) { this[p[1]] = v; } });
  });
  window.addEventListener('webkitAnimationEnd', function (e) { try { var n = document.createEvent('Event'); n.initEvent('animationend', true, true); e.target.dispatchEvent(n); } catch (x) { /* none */ } }, true);
})();
