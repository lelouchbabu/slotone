// Manual build step. Use an isolated, temporary Chrome profile and only public catalog pages.
import { chromium } from 'playwright-core'
import { createHash } from 'node:crypto'
import { spawn } from 'node:child_process'
import { mkdir, mkdtemp, readFile, writeFile, rm } from 'node:fs/promises'
import { fileURLToPath } from 'node:url'
import { tmpdir } from 'node:os'
import { join } from 'node:path'
import { setTimeout as delay } from 'node:timers/promises'
import { parseMenu } from './menu.mjs'

const assets = new URL('../app/src/main/assets/campus/', import.meta.url)
const { machines } = JSON.parse(await readFile(new URL('cravebox-machines.json', assets)))
const folder = new URL('products/', assets)
await mkdir(folder, { recursive: true })
const profile = await mkdtemp(join(tmpdir(), 'slotone-catalog-'))
const chrome = process.env.CHROME_PATH || 'C:\\Program Files\\Google\\Chrome\\Application\\chrome.exe'
const child = spawn(chrome, ['--headless=new', '--no-first-run', '--no-default-browser-check',
  '--user-data-dir=' + profile, '--remote-debugging-port=0', 'about:blank'], { windowsHide: true })
const menus = {}
const thumbnails = new Set()
let browser
try {
  const ws = await new Promise((resolve, reject) => {
    const timer = setTimeout(() => reject(Error('Chrome startup timed out')), 15000)
    child.on('error', reject)
    child.stderr.on('data', data => {
      const match = data.toString().match(/DevTools listening on (ws:\/\/127\.0\.0\.1:\d+\/\S+)/)
      if (match) { clearTimeout(timer); resolve(match[1]) }
    })
  })
  browser = await chromium.connectOverCDP(ws)
  const page = browser.contexts()[0].pages()[0]
  for (const machine of machines) {
    const pin = machine.vpin
    if (!/^\d{6}$/.test(pin) || menus[pin]) throw Error('Invalid or repeated V-Pin')
    const url = 'https://vendek.in/?qrcode=' + pin
    await page.goto(url, { waitUntil: 'domcontentloaded', timeout: 30000 })
    const proceed = page.locator('button').filter({ hasText: /^Proceed$/i })
    const welcome = page.locator('button').filter({ hasText: /get started/i })
    await welcome.or(proceed).first().waitFor({ timeout: 50000 })
    if (await welcome.isVisible()) await welcome.evaluate(button => button.click())
    await proceed.waitFor()
    const body = page.locator('body')
    const digits = (await body.innerText()).split('Proceed')[0].replace(/\s/g, '').slice(-6)
    if (digits !== pin || page.url() !== url) throw Error('Machine selection did not match')
    await proceed.evaluate(button => button.click())
    await page.waitForFunction(() => /^\d+ Products?/im.test(document.body.innerText), null, { timeout: 20000 })
    const items = parseMenu(await body.innerText())
    const fetchedAt = new Date().toISOString()
    console.log(pin, items.length, 'products')
    // Render the storefront's product thumbnails against white for offline display.
    // Product names, quantities and prices above always come from the public text.
    for (const item of items) {
      const { title } = item
      delete item.title
      const file = createHash('sha256').update(title).digest('hex').slice(0, 16) + '.png'
      if (!thumbnails.has(file)) {
        const preview = await page.evaluateHandle(title => {
          const img = Array.from(document.images).find(img => img.alt === title)
          if (!img) return null
          const picture = img.cloneNode()
          picture.removeAttribute('class')
          picture.style.cssText = 'position:fixed;z-index:2147483647;top:0;left:0;width:96px;height:96px;object-fit:contain;background:white;'
          document.body.append(picture)
          return picture
        }, title)
        if (preview.asElement()) {
          try {
            await preview.evaluate(img => img.decode())
            await preview.asElement().screenshot({ path: fileURLToPath(new URL(file, folder)), timeout: 4000 })
            thumbnails.add(file)
          } catch { console.warn('No thumbnail for', item.name) }
          finally { await preview.evaluate(img => img.remove()) }
        }
        await preview.dispose()
      }
      if (thumbnails.has(file)) item.thumbnailAsset = file
    }
    menus[pin] = { machine, fetchedAt, totalItems: items.length, inStockCount: items.filter(i => i.inStock).length,
      categories: [...new Set(items.map(i => i.category))].sort(), items }
  }
  await writeFile(new URL('cravebox-stock.json', assets), JSON.stringify(menus, null, 2) + '\n')
  console.log('Saved', thumbnails.size, 'product thumbnails')
} finally {
  await browser?.close()
  child.kill()
  await delay(500)
  await rm(profile, { recursive: true, force: true, maxRetries: 3 }).catch(() => {})
}
