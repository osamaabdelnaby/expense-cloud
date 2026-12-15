/**
 * Client-side OCR for receipt images, backed by tesseract.js.
 *
 * tesseract.js is imported lazily (dynamic import) the first time an image is
 * actually scanned, so its worker/core bundle is never pulled into the main app
 * chunk and text files / sample presets pay no cost. A single worker is reused
 * across scans; the language data is fetched from the public CDN on first use
 * and cached by the browser afterwards.
 *
 * If the worker cannot be created (e.g. offline, blocked CDN) the promise is
 * reset so a later attempt can retry, and the caller falls back to the
 * filename-hint path in ./receiptScan.
 */

let workerPromise = null
let onProgress = null

/** Forward tesseract's progress messages to the active scan callback. */
function forwardProgress(message) {
  if (!onProgress) return
  if (message && message.status === 'recognizing text' && typeof message.progress === 'number') {
    onProgress(message.progress)
  }
}

function getWorker() {
  if (!workerPromise) {
    workerPromise = import('tesseract.js')
      .then(({ createWorker }) => createWorker('eng', 1, { logger: forwardProgress }))
      .catch((error) => {
        // Allow a subsequent scan to retry (e.g. after reconnecting).
        workerPromise = null
        throw error
      })
  }
  return workerPromise
}

/**
 * Recognize the text in an image file.
 *
 * @param {File|Blob|string} input     image file, blob or object URL
 * @param {(progress:number)=>void} [progress] receives 0..1 as text is recognized
 * @returns {Promise<string>} the recognized text (empty string when nothing was read)
 */
export async function recognizeReceiptImage(input, progress) {
  onProgress = typeof progress === 'function' ? progress : null
  if (onProgress) onProgress(0)
  try {
    const worker = await getWorker()
    const { data } = await worker.recognize(input)
    return String(data?.text || '').trim()
  } finally {
    onProgress = null
  }
}

/** Tear the worker down (frees the WASM heap); safe to call when never started. */
export async function disposeOcr() {
  const pending = workerPromise
  workerPromise = null
  if (!pending) return
  try {
    const worker = await pending
    await worker.terminate()
  } catch {
    /* worker already gone — nothing to release */
  }
}
