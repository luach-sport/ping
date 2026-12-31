/* מידע: the yeshiva's calendar and its phone book, one under the other's button. */
(function () {
  'use strict';
  const T = window.T;
  let part = 'cal';
  T.D.info = () => (T.D.view && T.D.view.info) || { book: [], cal: [] };
  /** Today's events: the dot on the tab. */
  T.D.todayEvents = () => { const d = T.isoDay(new Date()); return T.D.info().cal.filter((e) => e.d === d).length; };
  const canAdd = () => !(T.D.view && T.D.view.banned) && !T.D.me().frz;
  T.canAddInfo = canAdd;

  T.V.info = {
    title: 'מידע',
    tab: 'info',
    top: () => T.tabTop(),
    render: (p) => {
      if (p && p.part) { part = p.part; delete p.part; }
      return T.netBar() + '<div class="page">' +
        '<div class="seg" role="tablist"><button class="' + (part === 'cal' ? 'on' : '') + '" data-act="infoPart" data-p="cal" data-k="i-cal">' + T.ic('calendar') + 'לוח שנה</button>' +
        '<button class="' + (part === 'book' ? 'on' : '') + '" data-act="infoPart" data-p="book" data-k="i-book">' + T.ic('book') + 'אלפון</button></div>' +
        (part === 'cal' ? T.calHtml() : T.bookHtml()) + '</div>';
    },
    mount: (root) => { if (part === 'cal') T.calMount(root); else T.bookMount(root); }
  };
  T.A.infoPart = (el) => { part = el.getAttribute('data-p'); T.R.render(true); };
})();
