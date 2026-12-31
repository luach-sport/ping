/* A full-screen editor (writing a status, working on a picture) over the current screen. */
(function () {
  'use strict';
  const T = window.T;
  /** Opens it; close is called when it is gone (also with the back button). Returns its element. */
  T.full = (cls, html, close) => {
    T.sheet('', close);
    T.$('#layer').innerHTML = '<div class="' + cls + '">' + html + '</div>';
    return T.$('#layer').firstElementChild;
  };
  /** Text over its own copy: the copy shows the colour behind the words, and makes the box as high as the text. */
  T.growBox = (id, placeholder) => '<div class="grow-in"><div class="mirror" aria-hidden="true"></div><textarea id="' + id + '" rows="1" dir="auto" placeholder="' + T.esc(placeholder) + '"></textarea></div>';
  T.growShow = (id, sty, em) => {
    const ta = T.$('#' + id);
    if (!ta) return;
    const m = ta.previousElementSibling, box = ta.parentNode;
    box.setAttribute('style', T.sty.css(sty) + 'font-size:' + em + 'em');
    ta.setAttribute('style', T.sty.css(sty));
    m.innerHTML = (sty && sty.m ? T.sty.html(ta.value, sty) : T.esc(ta.value)) + '​';
    m.style.color = 'transparent';
    const mk = T.$('.mk', m); if (mk) mk.style.color = 'transparent';
  };
})();
