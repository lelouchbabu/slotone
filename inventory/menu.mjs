// Only collect the product rows a visitor sees. No login, purchase or pairing.
export function parseMenu(text) {
  const count = Number(text.match(/^(\d+) Products?$/im)?.[1])
  const rows = text.split(/\n/).map(s => s.trim()).filter(Boolean)
  const items = []
  for (let i = 1; i + 1 < rows.length; i++) {
    const quantity = rows[i].match(/^(\d+) in stock$/i)
    const price = rows[i + 1].match(/^₹\s*(\d+(?:\.\d+)?)$/)
    if (!quantity || !price) continue
    const rupees = Number(price[1])
    const title = /^\d+\s*ml$/i.test(rows[i - 1]) && rows[i - 2] !== '+'
      ? rows[i - 2] + ' ' + rows[i - 1] : rows[i - 1]
    const name = title.replace(/(?:\s*\(\s*(?:rs\.?\s*)?|\s+|-)(\d+)\)?$/i,
      (suffix, n) => Number(n) === rupees ? '' : suffix).replace(/\s*[(~-]Rs\.?$/i, '').trim()
    if (!name || name.length > 140 || !Number.isFinite(rupees) || rupees <= 0) throw Error('Invalid product')
    const category = /marker|gum 50ml|stay\s?free|whisper|comfy|bella|amrutanjan|menstrual|listerine|fogg/i.test(name)
      ? 'Essentials'
      : /tropicana|milk(?! chocolate)|juice|water|gatorade|cream\s?bell|geks|alpha 8|sunfeast|milma|mogu|boba|smoodh|ocean|poko|cavins|jersey|fizz|boost|frooti|nimbooz|slice \d|^\d+ ml/i.test(name)
      ? 'Drinks' : 'Snacks'
    items.push({ title, id: String(i), name, category, left: Number(quantity[1]), price: rupees, inStock: Number(quantity[1]) > 0 })
  }
  if (!count || count !== items.length) throw Error('Incomplete menu (' + items.length + '/' + count + ')')
  return items
}
