/* The version here, and how a new Lite is installed: by hand. (Replaces the regular app's update screen.) */
(function () {
  'use strict';
  const T = window.T;
  T.V.update = {
    title: 'גרסה ועדכון',
    notabs: true,
    render: () => {
      const v = window.PING_VERSION || {};
      return '<div class="page"><div class="card"><h2>' + T.ic('star') + ' הגרסה בטלפון שלך</h2><p class="small muted">פינג לייט ' + T.esc(v.version || '1.0') + (v.build && v.build !== 'dev' ? ' · בנייה ' + T.esc(v.build) : '') + '</p></div>' +
        '<div class="card"><h2>' + T.ic('down') + ' איך מעדכנים</h2><p class="small muted">בלייט העדכון לא מגיע לבד. מקבלים את הקובץ החדש מחבר בבלוטות\', או מורידים מהאתר במחשב ומעבירים לטלפון.</p>' +
        '<p class="small muted">פותחים את הקובץ ומתקינים <b>מעל</b> הגרסה הישנה. לא מוחקים קודם את האפליקציה, וכל ההודעות נשארות.</p></div>' +
        '<p class="hint center">האתר: <b dir="ltr">' + T.SITE_SHORT + '</b></p></div>';
    }
  };
  T.updLine = () => ({ ready: false, text: 'גרסה ' + ((window.PING_VERSION || {}).version || '1.0') + '. מעדכנים עם קובץ חדש' });
  T.updBanner = () => '';
})();
