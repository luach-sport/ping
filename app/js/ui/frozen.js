/* An account that was replaced: its chat stays to read, and a button leads to the person's new account. */
(function () {
  'use strict';
  const T = window.T;
  T.frozenNote = (id) => {
    const to = T.D.person(id).to, p = to ? T.D.person(to) : null;
    return 'החשבון הזה הוחלף. אפשר לקרוא כאן, אבל לא לכתוב.' + (p && p.n ? '<button class="btn small" data-act="openChat" data-id="' + T.esc(to) + '">' + T.ic('chat') + 'לחשבון החדש של ' + T.esc(p.n) + '</button>' : '');
  };
  T.frozenMine = () => 'מנהל הרשת הקפיא את החשבון הזה, כי יש לך חשבון חדש. אפשר לקרוא, אבל לא לכתוב.';
})();
