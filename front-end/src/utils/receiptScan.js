/**
 * Receipt-scanning helpers for the New Claim "Interactive Receipt Scanner".
 *
 * Entirely client-side: turns uploaded / dropped receipt text into structured
 * claim fields (merchant, date, amount, currency, category) plus a
 * confidence + source indicator. Nothing here talks to the backend, so the
 * scanner works offline and never mutates server data.
 *
 * Image uploads cannot be OCR-ed without a network/OCR engine, so they degrade
 * gracefully to a best-effort filename hint with a "manual review" notice — the
 * one-click sample presets are the reliable, fully-offline demo path.
 */
import { extractAmount } from './aiAdvisor'

/** Claim categories the form accepts (mirrors NewClaimView). */
export const SCAN_CATEGORIES = ['TRAVEL', 'HOTEL', 'CLIENT_MEAL', 'EQUIPMENT']

/**
 * Keyword → category scoring table.
 *
 * The claim form only accepts four categories, so the wider vocabulary seen on
 * real receipts (transit, supplies, software, …) is folded onto them: transit /
 * travel → TRAVEL, accommodation → HOTEL, meals / dining → CLIENT_MEAL, and
 * supplies / software / gear → EQUIPMENT.
 */
const CATEGORY_KEYWORDS = {
  TRAVEL: [
    'flight', 'air', 'airline', 'airlines', 'airport', 'boarding', 'travel', 'trip',
    'taxi', 'uber', 'lyft', 'cab', 'rideshare', 'train', 'rail', 'railway', 'transit',
    'metro', 'subway', 'bus', 'ticket', 'station', 'mileage', 'fare', 'high-speed',
    'toll', 'parking', 'fuel', 'gas', 'petrol', 'car rental', 'rental'
  ],
  HOTEL: [
    'hotel', 'inn', 'resort', 'lodging', 'accommodation', 'stay', 'room', 'nights',
    'night', 'check-in', 'checkin', 'check-out', 'checkout', 'suite', 'guest',
    'hostel', 'bnb', 'airbnb'
  ],
  CLIENT_MEAL: [
    'restaurant', 'dining', 'meal', 'lunch', 'dinner', 'breakfast', 'cafe', 'café',
    'coffee', 'banquet', 'catering', 'client', 'entertain', 'entertainment',
    'bistro', 'bar', 'grill', 'menu', 'buffet', 'takeout', 'food', 'beverage',
    'drinks', 'hospitality'
  ],
  EQUIPMENT: [
    'equipment', 'laptop', 'notebook', 'monitor', 'screen', 'keyboard', 'mouse',
    'headset', 'phone', 'device', 'hardware', 'printer', 'chair', 'desk', 'gadget',
    'accessory', 'purchase', 'supplies', 'stationery', 'toner', 'ink', 'software',
    'license', 'licence', 'subscription', 'saas', 'cable', 'adapter', 'charger',
    'usb', 'ssd', 'ram'
  ]
}

/** Business-justification blurb auto-written into the claim description. */
export const RECEIPT_DESCRIPTIONS = {
  TRAVEL: 'Business travel expense captured from the scanned receipt.',
  HOTEL: 'Accommodation expense captured from the scanned receipt.',
  CLIENT_MEAL: 'Client entertainment expense captured from the scanned receipt.',
  EQUIPMENT: 'Equipment purchase captured from the scanned receipt.'
}

/**
 * One-click sample receipts so extraction can be demonstrated instantly,
 * offline, without hunting for a real file. Values are canonical — the scanner
 * trusts them over the free-text parse so demos are deterministic.
 */
export const SAMPLE_RECEIPTS = [
  {
    id: 'travel-flight',
    labelKey: 'scan.sampleTravel',
    merchant: 'Skylink Airlines',
    category: 'TRAVEL',
    amount: 1800.0,
    currency: 'CNY',
    date: '2026-11-28',
    text: [
      'SKYLINK AIRLINES',
      'Electronic Ticket Receipt',
      'Passenger: A. Chen',
      'Route: Shanghai (PVG) - Beijing (PEK)',
      'Ticket No: 781-2345678901',
      'Date: 2026-11-28',
      'Base fare 1,680.00 CNY',
      'Taxes 120.00 CNY',
      'Total 1,800.00 CNY',
      'Paid by corporate card'
    ].join('\n')
  },
  {
    id: 'hotel-stay',
    labelKey: 'scan.sampleHotel',
    merchant: 'Riverside Grand Hotel',
    category: 'HOTEL',
    amount: 1386.0,
    currency: 'CNY',
    date: '2026-11-30',
    text: [
      'RIVERSIDE GRAND HOTEL',
      'Invoice #: HT-2026-004512',
      'Guest: A. Chen',
      'Check-in: 2026-11-28  Check-out: 2026-11-30 (2 nights)',
      'Room charge 1,260.00',
      'Service fee 126.00',
      'Total: 1,386.00 CNY'
    ].join('\n')
  },
  {
    id: 'meal-client',
    labelKey: 'scan.sampleMeal',
    merchant: 'The Harbour Bistro',
    category: 'CLIENT_MEAL',
    amount: 1364.0,
    currency: 'CNY',
    date: '2026-11-29',
    text: [
      'THE HARBOUR BISTRO',
      'Client Dinner — Table 12',
      'Guests: 4',
      'Date: 2026-11-29',
      'Food & beverage 1,240.00',
      'Service charge 124.00',
      'Total Amount: 1,364.00 CNY'
    ].join('\n')
  },
  {
    id: 'transit-rail',
    labelKey: 'scan.sampleTransit',
    merchant: 'China Railway 12306',
    category: 'TRAVEL',
    amount: 73.0,
    currency: 'CNY',
    date: '2026-11-27',
    text: [
      'CHINA RAILWAY 12306',
      'High-Speed Rail Ticket',
      'G1234  Shanghai Hongqiao -> Hangzhou East',
      'Travel date: 2026-11-27',
      'Second class 73.00 CNY',
      'Total: 73.00 CNY'
    ].join('\n')
  }
]

const MONTHS = {
  jan: 1, feb: 2, mar: 3, apr: 4, may: 5, jun: 6,
  jul: 7, aug: 8, sep: 9, oct: 10, nov: 11, dec: 12
}

function pad2(value) {
  return String(value).padStart(2, '0')
}

function isoOrNull(year, month, day) {
  const y = Number(year)
  const m = Number(month)
  const d = Number(day)
  if (!y || !m || !d) return null
  if (m < 1 || m > 12 || d < 1 || d > 31) return null
  return `${y}-${pad2(m)}-${pad2(d)}`
}

/**
 * Pull the most likely receipt date out of free-form text, normalised to
 * YYYY-MM-DD. Handles ISO, DD/MM/YYYY, MM/DD/YYYY, D-M-YYYY and "Nov 5, 2026".
 */
export function extractDate(text) {
  const source = String(text || '')

  // 2026-11-28 / 2026.11.28 / 2026/11/28
  let m = /\b(\d{4})[-/.](\d{1,2})[-/.](\d{1,2})\b/.exec(source)
  if (m) return isoOrNull(m[1], m[2], m[3])

  // 28/11/2026 or 11/28/2026 — day-first when the first group is unambiguous.
  m = /\b(\d{1,2})[-/.](\d{1,2})[-/.](\d{4})\b/.exec(source)
  if (m) {
    const a = Number(m[1])
    const b = Number(m[2])
    if (a > 12) return isoOrNull(m[3], b, a)
    if (b > 12) return isoOrNull(m[3], a, b)
    return isoOrNull(m[3], b, a) // default to day-first (international)
  }

  // Nov 5, 2026 / 5 Nov 2026
  m = /\b([A-Za-z]{3,9})\.?\s+(\d{1,2}),?\s+(\d{4})\b/.exec(source)
  if (m && MONTHS[m[1].slice(0, 3).toLowerCase()]) {
    return isoOrNull(m[3], MONTHS[m[1].slice(0, 3).toLowerCase()], m[2])
  }
  m = /\b(\d{1,2})\s+([A-Za-z]{3,9})\.?\s+(\d{4})\b/.exec(source)
  if (m && MONTHS[m[2].slice(0, 3).toLowerCase()]) {
    return isoOrNull(m[3], MONTHS[m[2].slice(0, 3).toLowerCase()], m[1])
  }

  return ''
}

/** Detect the receipt currency; defaults to CNY for anything unrecognised. */
function detectCurrency(text) {
  const source = String(text || '')
  if (/¥|cny|rmb|yuan|元|人民币/i.test(source)) return 'CNY'
  if (/€|eur\b/i.test(source)) return 'EUR'
  if (/£|gbp\b/i.test(source)) return 'GBP'
  if (/jpy|円|yen\b/i.test(source)) return 'JPY'
  if (/hkd|hk\$/i.test(source)) return 'HKD'
  if (/\$|usd\b/i.test(source)) return 'USD'
  return 'CNY'
}

/** Title-case an ALL-CAPS merchant line, otherwise leave it untouched. */
function titleish(raw) {
  const value = String(raw || '').trim()
  if (!value) return ''
  if (value === value.toUpperCase()) {
    return value.toLowerCase().replace(/\b\w/g, (c) => c.toUpperCase())
  }
  return value
}

const MERCHANT_LABEL =
  /^(merchant|vendor|store|payee|biller|sold\s*by|from|supplier)\b/i
const NON_MERCHANT =
  /^(invoice|receipt|ticket|date|total|amount|guest|passenger|route|tax|subtotal|taxes|service|check|table|travel|gst|vat|qty|item)\b/i

/** Best-effort merchant/vendor name from labelled lines, caps lines or filename. */
export function extractMerchant(text, filename = '') {
  const lines = String(text || '')
    .split(/\r?\n/)
    .map((line) => line.trim())
    .filter(Boolean)

  for (const line of lines) {
    const match = /(?:merchant|vendor|store|payee|biller|sold\s*by|supplier)\s*[:\-]\s*(.+)$/i.exec(line)
    if (match && match[1].trim()) return titleish(match[1].trim())
  }

  // A prominent ALL-CAPS business name within the first few lines.
  for (const line of lines.slice(0, 4)) {
    const cleaned = line.replace(/[^A-Za-z&.'\- ]/g, '').trim()
    if (cleaned.length >= 3 && cleaned === cleaned.toUpperCase() && /[A-Z]/.test(cleaned) && !NON_MERCHANT.test(cleaned)) {
      return titleish(line.replace(/[^A-Za-z&.'\- ]/g, ' ').replace(/\s+/g, ' ').trim())
    }
  }

  // First mostly-alphabetic line that is not a known label.
  for (const line of lines.slice(0, 4)) {
    if (/^[A-Za-z][A-Za-z&.'\- ]{2,}$/.test(line) && !MERCHANT_LABEL.test(line) && !NON_MERCHANT.test(line)) {
      return titleish(line)
    }
  }

  // Filename hint, e.g. "hotel-receipt-2026.jpg" → "Hotel".
  const base = String(filename || '')
    .replace(/\.[a-z0-9]+$/i, '')
    .replace(/[_-]+/g, ' ')
    .trim()
  const words = base
    .split(/\s+/)
    .filter((w) => /[A-Za-z]/.test(w) && !/^(receipt|invoice|scan|img|image|photo|screenshot|copy)$/i.test(w) && !/\d/.test(w))
  return words.length ? titleish(words.slice(0, 3).join(' ')) : ''
}

/** Score receipt text against the category keyword table. */
export function categoryFromText(text, fallback = '') {
  const haystack = ` ${String(text || '').toLowerCase()} `
  let best = fallback
  let bestScore = 0
  for (const [category, words] of Object.entries(CATEGORY_KEYWORDS)) {
    const score = words.reduce((sum, word) => sum + (haystack.includes(word) ? 1 : 0), 0)
    if (score > bestScore) {
      best = category
      bestScore = score
    }
  }
  return best
}

/* ------------------------------------------------------------------ *
 * Amount extraction — prioritise the receipt's final total.
 * ------------------------------------------------------------------ */

// A single money token: thousands-grouped or plain decimals.
const NUMBER_TOKEN = /(\d{1,3}(?:,\d{3})+(?:\.\d{1,2})?|\d+(?:\.\d{1,2})?)/g

// "Grand Total", "Amount Due", "Total Amount", "Balance Due", … win over a
// bare "Total". The leading \b keeps "subtotal paid" from matching "total paid".
const TOTAL_STRONG =
  /\b(grand\s+total|total\s+amount|amount\s+due|total\s+due|balance\s+due|net\s+total|total\s+paid|amount\s+payable|amount\s+paid|amount\s+charged)\b/i

// A bare "Total" only counts when the line is not a subtotal/tax/tip line.
const TOTAL_WEAK = /\btotal\b/i
const TOTAL_NEG =
  /(sub\s*-?\s*total|subtotal|\btax\b|\bvat\b|\bgst\b|\btip\b|\bgratuity\b|service\s+charge|\bchange\b|\btender|\bdiscount\b|\bshipping\b|\bcash\b|\bpoints?\b|balance\s+forward)/i

/** All plausible money values on one line, skipping date/time fragments. */
function numbersInLine(line) {
  const out = []
  let match
  NUMBER_TOKEN.lastIndex = 0
  while ((match = NUMBER_TOKEN.exec(line)) !== null) {
    const before = line[match.index - 1]
    const after = line[match.index + match[0].length]
    if ('-/:%'.includes(before) || '-/:'.includes(after)) continue
    const value = Number(match[1].replace(/,/g, ''))
    if (!Number.isNaN(value) && value > 0 && value <= 1_000_000) out.push(value)
  }
  return out
}

/** The most likely amount on a single line (totals are the largest figure). */
function bestAmountInLine(line) {
  const values = numbersInLine(line)
  return values.length ? Math.max(...values) : null
}

/**
 * Pull the receipt's final payable amount out of free-form / OCR text, favouring
 * TOTAL / GRAND TOTAL / AMOUNT DUE lines over line items, subtotal, tax and tip.
 * Falls back to a currency-marked (else largest) figure when no total line
 * exists, and to `extractAmount` as the last resort.
 */
export function extractTotalAmount(text) {
  const source = String(text || '')
  let strong = null
  let weak = null

  for (const rawLine of source.split(/\r?\n/)) {
    const line = rawLine.trim()
    if (!line) continue
    const value = bestAmountInLine(line)
    if (value == null) continue
    if (TOTAL_STRONG.test(line)) {
      strong = value // keep the last strong total (grand totals sit at the bottom)
    } else if (TOTAL_WEAK.test(line) && !TOTAL_NEG.test(line)) {
      weak = value
    }
  }

  if (strong != null) return strong
  if (weak != null) return weak
  return extractAmount(source)
}

function finalize(meta, source) {
  const found = []
  if (meta.merchant) found.push('merchant')
  if (meta.date) found.push('date')
  if (Number(meta.amount) > 0) found.push('amount')
  if (meta.category) found.push('category')

  const core = ['merchant', 'date', 'amount'].filter((key) => found.includes(key)).length
  const confidence = core >= 3 ? 'high' : core === 2 ? 'medium' : 'low'

  return {
    merchant: meta.merchant || '',
    date: meta.date || '',
    amount: Number(meta.amount) || 0,
    currency: meta.currency || 'CNY',
    category: meta.category || '',
    source,
    confidence,
    found,
    missing: ['merchant', 'date', 'amount'].filter((key) => !found.includes(key)),
    note: ''
  }
}

/** Parse free-form receipt text (uploaded file or OCR output) into fields. */
export function parseReceiptText(text, { filename = '', defaultCategory = 'TRAVEL' } = {}) {
  const source = String(text || '')
  return finalize(
    {
      merchant: extractMerchant(source, filename),
      date: extractDate(source),
      amount: extractTotalAmount(source),
      currency: detectCurrency(source),
      category: categoryFromText(source, defaultCategory)
    },
    'SMART_PARSE'
  )
}

/**
 * Image uploads have no readable text offline: fall back to filename hints and
 * flag the result for manual review.
 */
export function parseReceiptImage(filename) {
  const base = String(filename || '').replace(/\.[a-z0-9]+$/i, '').replace(/[_-]+/g, ' ')
  const result = finalize(
    {
      merchant: extractMerchant('', filename),
      date: '',
      amount: 0,
      currency: 'CNY',
      category: categoryFromText(base, '')
    },
    'OCR'
  )
  result.note = 'fallbackImage'
  return result
}

/** Read a dropped/selected file and extract structured fields. */
export async function parseReceiptFile(file) {
  const name = file?.name || ''
  const type = file?.type || ''
  const isText = /^text\//.test(type) || /\.(txt|csv|md|json|log|eml|text)$/i.test(name)

  if (isText) {
    try {
      const text = await file.text()
      const result = parseReceiptText(text, { filename: name })
      if (!result.found.length) result.note = 'fallbackEmpty'
      return result
    } catch {
      const empty = finalize({}, 'SMART_PARSE')
      empty.note = 'fallbackEmpty'
      return empty
    }
  }

  // Anything else (image, pdf, …) → best-effort hint + manual review.
  return parseReceiptImage(name)
}
