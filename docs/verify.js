// Compare the chosen file to the release manifest in the HTML. No upload.
const input = document.querySelector('#package-file')
const statusBox = document.querySelector('#result')
const packages = [...document.querySelectorAll('[data-sha256]')]
const vi = document.documentElement.lang === 'vi'
const say = (en, vn) => vi ? vn : en
function show(text, kind = '') {
  statusBox.textContent = text
  statusBox.dataset.kind = kind
}
let sequence = 0
input.addEventListener('change', async () => {
  const ticket = ++sequence
  const file = input.files[0]
  if (!file) return show('')
  if (!globalThis.crypto?.subtle) {
    return show(say('Open this page over HTTPS or compare SHA256SUMS.txt manually.', 'Hãy mở trang qua HTTPS hoặc đối chiếu thủ công với SHA256SUMS.txt.'), 'bad')
  }
  if (file.size > 64 * 1024 * 1024) {
    return show(say('This file is larger than any package in v1.0.0.', 'Tệp lớn hơn mọi gói trong bản v1.0.0.'), 'bad')
  }
  show(say('Reading file…','Đang đọc tệp…'))
  try {
    const hash = await crypto.subtle.digest('SHA-256', await file.arrayBuffer())
    if (ticket !== sequence) return
    const hex = [...new Uint8Array(hash)].map(n => n.toString(16).padStart(2, '0')).join('')
    const match = packages.find(row => row.dataset.sha256 === hex)
    const message = match
      ? say('Matches v1.0.0 · ', 'Khớp bản v1.0.0 · ') + match.dataset.filename
      : say('No matching package in v1.0.0. Do not install this file.', 'Tệp không khớp gói nào trong bản v1.0.0. Không cài tệp này.')
    show(message + '\nSHA-256  ' + hex, match ? 'good' : 'bad')
  } catch {
    if (ticket === sequence) show(say('Could not read this file.', 'Không đọc được tệp này.'), 'bad')
  }
})
