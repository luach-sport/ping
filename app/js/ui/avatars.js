/* Round pictures: a person's photo (loaded when shown) or initials; the yeshiva; a group. */
(function () {
  'use strict';
  const T = window.T;

  /** p: a person {id, n, ph}. size: '', 's' or 'xl'. */
  T.pic = (p, size) => {
    p = p || {};
    return '<span class="pic' + (size ? ' ' + size : '') + (T.vip.frame(p.id) ? ' gold' : '') + '" style="background-color:' + T.color(p.id) + '"' + (p.ph ? ' data-ph="' + T.esc(p.ph) + '"' : '') +
      ' aria-hidden="true">' + T.esc(T.initials(p.n)) + '</span>';
  };

  /** A picture that opens the photo big when tapped (if the person has one), like in WhatsApp. */
  T.picView = (p, size) => {
    p = p || {};
    if (!p.ph) return T.pic(p, size);
    return T.pic(p, size).replace('<span class="pic', '<span data-act="viewPhoto" data-ph="' + T.esc(p.ph) + '" data-n="' + T.esc(p.n || '') + '"' + (size === 'xl' ? ' tabindex="0"' : '') + ' class="pic tappable')
      .replace(' data-ph="' + T.esc(p.ph) + '" aria-hidden="true"', ' aria-label="תמונת הפרופיל"');
  };
  T.A.viewPhoto = (el) => {
    T.D.image(el.getAttribute('data-ph')).then((url) => { if (url) T.viewer(url, null, el.getAttribute('data-n')); else T.toast('התמונה עוד לא הגיעה לטלפון הזה'); });
  };

  /** The picture of a chat: the yeshiva's icon, a group icon, or the person. */
  T.chatPic = (id, size) => {
    if (id === 'main') return '<span class="pic' + (size ? ' ' + size : '') + '" style="background:#1F4E8C url(icon.png) center/cover" aria-hidden="true"></span>';
    if (id.indexOf('g:') === 0) {
      const g = T.D.group(id), ph = g && g.ph;
      if (ph && size === 'xl') return '<span data-act="viewPhoto" data-ph="' + T.esc(ph) + '" data-n="' + T.esc(g.n || '') + '" tabindex="0" class="pic xl tappable" style="background-color:' + T.color(id) + '" aria-label="תמונת הקבוצה">' + T.ic('group') + '</span>';
      return '<span class="pic' + (size ? ' ' + size : '') + '" style="background-color:' + T.color(id) + '"' + (ph ? ' data-ph="' + T.esc(ph) + '"' : '') + ' aria-hidden="true">' + T.ic('group') + '</span>';
    }
    return (size === 'xl' ? T.picView : T.pic)(T.D.person(id), size);
  };

  /** Fills in the photos of the pictures on the screen. */
  T.loadPhotos = (root) => {
    T.$$('[data-ph]', root).forEach((el) => {
      const k = el.getAttribute('data-ph');
      if (el.getAttribute('data-ph-done') === k) return;
      T.D.image(k).then((url) => {
        if (!url) return;
        el.style.backgroundImage = 'url(' + url + ')';
        el.classList.add('has-photo');
        el.setAttribute('data-ph-done', k);
      });
    });
  };
})();
