import { test } from 'node:test'
import assert from 'node:assert/strict'
import { parseMenu } from './menu.mjs'

const sample = [
  '2 Products', 'You can select upto 3 products',
  'Milma Mango Fruit drink', '200 ml', '6 in stock', '₹ 20.00', 'Add', '+',
  'Snickers Berry Whip 75', '4 in stock', '₹ 75.00', 'Add', '+',
].join('\n')

test('parse a public catalog without using cart controls as product data', () => {
  const products = parseMenu(sample)
  assert.deepEqual(products.map(p => [p.name, p.left, p.price, p.category]), [
    ['Milma Mango Fruit drink 200 ml', 6, 20, 'Drinks'],
    ['Snickers Berry Whip', 4, 75, 'Snacks'],
  ])
})

test('reject partial or unrecognised menus instead of reporting an empty machine', () => {
  assert.throws(() => parseMenu(sample.replace('2 Products', '3 Products')))
  assert.throws(() => parseMenu('Select a Machine'))
  assert.throws(() => parseMenu(sample.replace('₹ 75.00', 'loading')))
})

test('milk chocolate bars are snacks', () => {
  const [bar] = parseMenu('1 Product\nGalaxy Smooth Milk Chocolate 100\n10 in stock\n₹ 100.00')
  assert.equal(bar.category, 'Snacks')
})
