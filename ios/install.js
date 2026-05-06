const input = document.getElementById("install-url");
const qrHost = document.getElementById("qr");
const refreshButton = document.getElementById("refresh-qr");
const copyButton = document.getElementById("copy-url");

const QR_VERSION = 5;
const QR_SIZE = 21 + (QR_VERSION - 1) * 4;
const QR_DATA_CODEWORDS = 108;
const QR_ECC_CODEWORDS = 26;
const QR_ALIGNMENTS = [6, 30];

init();

async function init() {
  input.value = await defaultInstallUrl();
  renderQr();
  refreshButton.addEventListener("click", renderQr);
  copyButton.addEventListener("click", copyUrl);
  input.addEventListener("input", renderQr);
}

async function defaultInstallUrl() {
  const params = new URLSearchParams(location.search);
  const fromParam = params.get("url");
  if (fromParam) {
    return fromParam;
  }

  if (["localhost", "127.0.0.1"].includes(location.hostname)) {
    try {
      const response = await fetch("./server-info");
      const info = await response.json();
      if (info.addresses && info.addresses.length > 0) {
        return `${location.protocol}//${info.addresses[0]}:${location.port || "4175"}/`;
      }
    } catch {
      return `http://PC의-IP주소:${location.port || "4175"}/`;
    }
  }
  return new URL("./", location.href).href;
}

function renderQr() {
  const url = input.value.trim();
  if (!url) {
    qrHost.innerHTML = "";
    return;
  }
  try {
    qrHost.innerHTML = createQrSvg(url);
  } catch (error) {
    qrHost.innerHTML = `<p class="qr-error">${escapeHtml(error.message)}</p>`;
  }
}

async function copyUrl() {
  const value = input.value.trim();
  if (!value) {
    return;
  }
  try {
    await navigator.clipboard.writeText(value);
    copyButton.textContent = "복사됨";
    setTimeout(() => {
      copyButton.textContent = "주소 복사";
    }, 1400);
  } catch {
    input.select();
    document.execCommand("copy");
  }
}

function createQrSvg(text) {
  const modules = createQrModules(text);
  const quiet = 4;
  const viewSize = QR_SIZE + quiet * 2;
  const rects = [];
  for (let y = 0; y < QR_SIZE; y++) {
    for (let x = 0; x < QR_SIZE; x++) {
      if (modules[y][x]) {
        rects.push(`<rect x="${x + quiet}" y="${y + quiet}" width="1" height="1"/>`);
      }
    }
  }
  return `<svg viewBox="0 0 ${viewSize} ${viewSize}" role="img" aria-label="설치 주소 QR 코드" xmlns="http://www.w3.org/2000/svg">
    <rect width="${viewSize}" height="${viewSize}" fill="#fff"/>
    <g fill="#111">${rects.join("")}</g>
  </svg>`;
}

function createQrModules(text) {
  const bytes = Array.from(new TextEncoder().encode(text));
  if (bytes.length > 106) {
    throw new Error("주소가 너무 깁니다. 짧은 주소를 사용하세요.");
  }

  const data = encodeData(bytes);
  const ecc = reedSolomonRemainder(data, QR_ECC_CODEWORDS);
  const codewords = data.concat(ecc);
  const bits = [];
  codewords.forEach((byte) => {
    for (let i = 7; i >= 0; i--) {
      bits.push(((byte >>> i) & 1) === 1);
    }
  });

  const modules = Array.from({ length: QR_SIZE }, () => Array(QR_SIZE).fill(false));
  const reserved = Array.from({ length: QR_SIZE }, () => Array(QR_SIZE).fill(false));

  const setFunction = (x, y, black) => {
    if (x < 0 || y < 0 || x >= QR_SIZE || y >= QR_SIZE) {
      return;
    }
    modules[y][x] = black;
    reserved[y][x] = true;
  };

  drawFinder(setFunction, 0, 0);
  drawFinder(setFunction, QR_SIZE - 7, 0);
  drawFinder(setFunction, 0, QR_SIZE - 7);
  drawTiming(setFunction, reserved);
  drawAlignment(setFunction, reserved);
  reserveFormat(reserved);
  setFunction(8, QR_SIZE - 8, true);

  placeData(modules, reserved, bits);
  applyMask(modules, reserved, 0);
  drawFormatBits(setFunction, 0);
  return modules;
}

function encodeData(bytes) {
  const bits = [];
  appendBits(bits, 0b0100, 4);
  appendBits(bits, bytes.length, 8);
  bytes.forEach((byte) => appendBits(bits, byte, 8));

  const capacityBits = QR_DATA_CODEWORDS * 8;
  appendBits(bits, 0, Math.min(4, capacityBits - bits.length));
  while (bits.length % 8 !== 0) {
    bits.push(false);
  }

  const data = [];
  for (let i = 0; i < bits.length; i += 8) {
    let value = 0;
    for (let j = 0; j < 8; j++) {
      value = (value << 1) | (bits[i + j] ? 1 : 0);
    }
    data.push(value);
  }

  const pads = [0xec, 0x11];
  for (let i = 0; data.length < QR_DATA_CODEWORDS; i++) {
    data.push(pads[i % 2]);
  }
  return data;
}

function appendBits(bits, value, length) {
  for (let i = length - 1; i >= 0; i--) {
    bits.push(((value >>> i) & 1) === 1);
  }
}

function drawFinder(setFunction, x, y) {
  for (let dy = -1; dy <= 7; dy++) {
    for (let dx = -1; dx <= 7; dx++) {
      const xx = x + dx;
      const yy = y + dy;
      const inPattern = dx >= 0 && dx <= 6 && dy >= 0 && dy <= 6;
      const black = inPattern && (
        dx === 0 || dx === 6 || dy === 0 || dy === 6 ||
        (dx >= 2 && dx <= 4 && dy >= 2 && dy <= 4)
      );
      setFunction(xx, yy, black);
    }
  }
}

function drawTiming(setFunction, reserved) {
  for (let i = 8; i < QR_SIZE - 8; i++) {
    if (!reserved[6][i]) {
      setFunction(i, 6, i % 2 === 0);
    }
    if (!reserved[i][6]) {
      setFunction(6, i, i % 2 === 0);
    }
  }
}

function drawAlignment(setFunction, reserved) {
  QR_ALIGNMENTS.forEach((cx) => {
    QR_ALIGNMENTS.forEach((cy) => {
      if (reserved[cy][cx]) {
        return;
      }
      for (let dy = -2; dy <= 2; dy++) {
        for (let dx = -2; dx <= 2; dx++) {
          const dist = Math.max(Math.abs(dx), Math.abs(dy));
          setFunction(cx + dx, cy + dy, dist === 2 || dist === 0);
        }
      }
    });
  });
}

function reserveFormat(reserved) {
  const reserve = (x, y) => {
    if (x >= 0 && y >= 0 && x < QR_SIZE && y < QR_SIZE) {
      reserved[y][x] = true;
    }
  };

  for (let i = 0; i <= 8; i++) {
    reserve(8, i);
    reserve(i, 8);
  }
  for (let x = QR_SIZE - 8; x < QR_SIZE; x++) {
    reserve(x, 8);
  }
  for (let y = QR_SIZE - 7; y < QR_SIZE; y++) {
    reserve(8, y);
  }
}

function placeData(modules, reserved, bits) {
  let bitIndex = 0;
  let upward = true;

  for (let right = QR_SIZE - 1; right >= 1; right -= 2) {
    if (right === 6) {
      right--;
    }
    for (let vert = 0; vert < QR_SIZE; vert++) {
      const y = upward ? QR_SIZE - 1 - vert : vert;
      for (let dx = 0; dx < 2; dx++) {
        const x = right - dx;
        if (!reserved[y][x]) {
          modules[y][x] = bitIndex < bits.length ? bits[bitIndex] : false;
          bitIndex++;
        }
      }
    }
    upward = !upward;
  }
}

function applyMask(modules, reserved, mask) {
  for (let y = 0; y < QR_SIZE; y++) {
    for (let x = 0; x < QR_SIZE; x++) {
      if (!reserved[y][x] && maskApplies(mask, x, y)) {
        modules[y][x] = !modules[y][x];
      }
    }
  }
}

function maskApplies(mask, x, y) {
  if (mask === 0) {
    return (x + y) % 2 === 0;
  }
  return false;
}

function drawFormatBits(setFunction, mask) {
  const bits = formatBits(mask);
  const bit = (index) => ((bits >>> index) & 1) === 1;

  for (let i = 0; i <= 5; i++) {
    setFunction(8, i, bit(i));
  }
  setFunction(8, 7, bit(6));
  setFunction(8, 8, bit(7));
  setFunction(7, 8, bit(8));
  for (let i = 9; i < 15; i++) {
    setFunction(14 - i, 8, bit(i));
  }

  for (let i = 0; i < 8; i++) {
    setFunction(QR_SIZE - 1 - i, 8, bit(i));
  }
  for (let i = 8; i < 15; i++) {
    setFunction(8, QR_SIZE - 15 + i, bit(i));
  }
}

function formatBits(mask) {
  const eclLow = 1;
  const data = (eclLow << 3) | mask;
  let remainder = data;
  for (let i = 0; i < 10; i++) {
    remainder = (remainder << 1) ^ (((remainder >>> 9) & 1) ? 0x537 : 0);
  }
  return ((data << 10) | (remainder & 0x3ff)) ^ 0x5412;
}

function reedSolomonRemainder(data, degree) {
  const generator = reedSolomonGenerator(degree);
  const result = Array(degree).fill(0);
  data.forEach((byte) => {
    const factor = byte ^ result[0];
    result.shift();
    result.push(0);
    for (let i = 0; i < degree; i++) {
      result[i] ^= gfMultiply(generator[i + 1], factor);
    }
  });
  return result;
}

function reedSolomonGenerator(degree) {
  let result = [1];
  for (let i = 0; i < degree; i++) {
    const next = Array(result.length + 1).fill(0);
    for (let j = 0; j < result.length; j++) {
      next[j] ^= result[j];
      next[j + 1] ^= gfMultiply(result[j], GF_EXP[i]);
    }
    result = next;
  }
  return result;
}

const GF_EXP = Array(512).fill(0);
const GF_LOG = Array(256).fill(0);
let gfValue = 1;
for (let i = 0; i < 255; i++) {
  GF_EXP[i] = gfValue;
  GF_LOG[gfValue] = i;
  gfValue <<= 1;
  if (gfValue & 0x100) {
    gfValue ^= 0x11d;
  }
}
for (let i = 255; i < GF_EXP.length; i++) {
  GF_EXP[i] = GF_EXP[i - 255];
}

function gfMultiply(a, b) {
  if (a === 0 || b === 0) {
    return 0;
  }
  return GF_EXP[GF_LOG[a] + GF_LOG[b]];
}

function escapeHtml(value) {
  return String(value)
    .replaceAll("&", "&amp;")
    .replaceAll("<", "&lt;")
    .replaceAll(">", "&gt;")
    .replaceAll('"', "&quot;")
    .replaceAll("'", "&#039;");
}
