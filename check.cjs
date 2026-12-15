const { chromium } = require('./target/node_modules/playwright-core')
const { spawn } = require('node:child_process')
const { once } = require('node:events')
const fs = require('node:fs')
const assert = require('node:assert/strict')
const db = fs.mkdtempSync('target/browser-') + '/validator.db'
let server, browser

async function start() {
  server = spawn('java', ['-jar', 'target/csv-check.jar', '--server.port=0', '--validator.database=' + db])
  server.stderr.pipe(process.stderr)
  return new Promise((resolve, reject) => {
    let output = ''
    const timeout = setTimeout(() => reject(Error(output || '启动超时')), 30000)
    server.once('error', reject)
    server.once('exit', () => {
      clearTimeout(timeout)
      reject(Error(output))
    })
    server.stdout.on('data', data => {
      output += data
      const port = output.match(/Tomcat started on port\(s\): (\d+)/)
      if (port) {
        clearTimeout(timeout)
        resolve('http://127.0.0.1:' + port[1])
      }
    })
  })
}

async function run() {
  const url = await start()
  browser = await chromium.launch({ channel: 'msedge', headless: true })
  const page = await browser.newPage({ viewport: { width: 1230, height: 900 } })
  page.setDefaultTimeout(7000)
  const click = name => page.getByRole('button', { name, exact: true }).click()
  async function download(index) {
    const pending = page.waitForEvent('download')
    await page.locator('a').nth(index).click()
    const file = await pending
    assert.equal(file.suggestedFilename(), index ? 'invalid.csv' : 'valid.csv')
    const text = fs.readFileSync(await file.path(), 'utf8')
    assert.equal(text.trim().split('\n').length, 4)
    assert.ok(text.includes(index ? '邮箱重复' : '"孙七,实习"'))
    return text
  }
  await page.goto(url)
  await page.setInputFiles('#file', 'samples/missing.csv')
  await page.getByText('缺少表头字段 department').waitFor()
  const chooser = page.waitForEvent('filechooser')
  await page.click('#choose')
  await (await chooser).setFiles('samples/sample.csv')
  await page.waitForSelector('tbody')
  await page.screenshot({ path: 'target/view.png', fullPage: true })
  assert.deepEqual(await page.locator('.metrics b').allTextContents(), ['6', '3', '3'])
  for (const [name, numbers] of [['合格', '126'], ['不合格', '345'], ['全部', '123456']]) {
    await click(name)
    assert.equal((await page.locator('tbody tr td:first-child').allTextContents()).join(''), numbers)
  }
  const good = await download(0)
  const bad = await download(1)
  const exited = once(server, 'exit')
  server.kill()
  await exited
  await page.goto(await start())
  await click('历史记录')
  await click('查看详情')
  assert.equal(await download(0), good)
  assert.equal(await download(1), bad)
  console.log('Edge PASS: upload error, 6/3/3, filters, both CSV files identical after restart')
}

run().catch(error => {
  console.error(error)
  process.exitCode = 1
}).finally(async () => {
  server?.kill()
  await browser?.close()
})
