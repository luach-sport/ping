/* How long a text may be. Nothing is ever cut quietly: too long = a message, and the text stays in the box. */
(function () {
  'use strict';
  const T = window.T;
  T.MAX_TEXT = 50000;
  const num = (n) => String(n).replace(/\B(?=(\d{3})+(?!\d))/g, ',');
  T.num = num;
  /** Is this text not too long to send? If it is: says so. */
  T.fits = (x, max) => {
    const top = max || T.MAX_TEXT;
    if ((x || '').length <= top) return true;
    T.toast('הטקסט ארוך מדי: ' + num(x.length) + ' תווים, ואפשר עד ' + num(top) + '. הוא נשאר כאן, אפשר לחלק אותו לשניים');
    return false;
  };
  /** Words for what Android answered when something wasn't sent. */
  const WHY = {
    'text too long': 'הטקסט ארוך מדי', 'too big': 'ההודעה גדולה מדי לבלוטות\'', 'frozen': 'החשבון הזה הוחלף, אי אפשר לכתוב בו', 'blocked': 'החשבון חסום',
    'file too big': 'הקובץ גדול מדי: אפשר עד 100KB', 'bad file': 'אי אפשר לשלוח את הקובץ הזה', 'voice too big': 'השמע גדול מדי', 'no sound': 'לא נמצא שמע בקובץ',
    'no app': 'אין בטלפון אפליקציה לבחירת קבצים', 'too slow': 'הטלפון לא הצליח לעבד את הקובץ', 'not admin': 'רק מנהל הרשת יכול', 'locked': 'הטלפון ננעל, צריך להיכנס שוב',
    'wrong code': 'הקוד לא נכון', 'wait': 'יותר מדי ניסיונות. מחכים דקה ומנסים שוב', 'short code': 'הקוד צריך להיות לפחות 4 תווים', 'short': 'הסיסמה צריכה להיות לפחות 6 תווים',
    'already here': 'החשבון הזה כבר בטלפון', 'no backup': 'לא נמצא גיבוי עם הסיסמה הזאת. אולי הוא עוד לא הגיע לטלפון הזה', 'wrong password': 'הסיסמה לא נכונה, או שזה לא קובץ גיבוי של פינג',
    'broken file': 'הקובץ פגום או לא שלם', 'others': 'קודם מסירים מהטלפון את החשבונות האחרים', 'last': 'זה החשבון האחרון בטלפון', 'voted': 'כבר הצבעת בסקר הזה, ואי אפשר לשנות', 'no status': 'הסטטוס כבר לא קיים', 'trial': 'זאת גרסת ניסיון, היא לא עוברת לטלפונים אחרים'
  };
  T.why = (e) => { const m = e && e.message ? e.message : String(e); return WHY[m] || m; };
})();
