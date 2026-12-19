/* Emoji: a panel under the typing line, and quick reactions to a message. Only emoji that old phones (Android 6) can
   show, so nobody sees empty squares. */
(function () {
  'use strict';
  const T = window.T;
  T.QUICK = ['👍', '❤️', '😂', '😮', '😢', '🙏'];
  T.EMOJI = ('😀 😁 😂 😃 😄 😅 😆 😉 😊 😋 😎 😍 😘 🙂 🤗 🤔 😐 😑 😶 🙄 😏 😣 😥 😮 🤐 😯 😪 😫 😴 😌 😛 😜 😝 😒 😓 😔 😕 🙃 🤑 😲 🙁 😖 😞 😟 😤 😢 😭 😦 😧 😨 😩 😬 😰 😱 😳 😵 😡 😠 😷 🤒 🤕 😇 🤓 ' +
    '👍 👎 👌 ✌️ 🤞 👏 🙌 🙏 💪 👋 ✋ 👊 ✊ 🤝 👀 ' +
    '❤️ 💙 💚 💛 💜 🖤 💔 💯 ✅ ❌ ❗ ❓ ⭐ 🔥 ✨ 🎉 🎊 🎁 🎂 🍰 ☕ 🍕 🍔 🍎 🍫 🏆 ⚽ 🏀 📚 📖 ✏️ 📝 📅 ⏰ 🕯️ 🔔 📢 💡 🔑 🏠 🚗 🌙 ☀️ 🌧️ ❄️ 🌹 🌳').split(' ');

  /** The panel's HTML: a grid of buttons that call `act` with data-e. */
  T.emojiGrid = (act) => '<div class="emoji-grid">' + T.EMOJI.map((e) => '<button class="em" data-act="' + act + '" data-e="' + e + '">' + e + '</button>').join('') + '</div>';

  /** Puts text into a textarea where the cursor is. */
  T.insertAt = (ta, text) => {
    const a = ta.selectionStart == null ? ta.value.length : ta.selectionStart, b = ta.selectionEnd == null ? a : ta.selectionEnd;
    ta.value = ta.value.slice(0, a) + text + ta.value.slice(b);
    const p = a + text.length;
    try { ta.setSelectionRange(p, p); } catch (e) { /* old WebView */ }
    ta.dispatchEvent(new Event('input'));
  };
})();
