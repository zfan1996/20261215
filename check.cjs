const {chromium}=require('./target/node_modules/playwright-core'), {spawn}=require('child_process'), fs=require('fs')
const assert=require('node:assert/strict')
let server,b
async function start(){
 server=spawn('java',['-Dport=0','-Ddb=target/check.db','-jar','target/csv-check.jar'])
 server.stderr.pipe(process.stderr)
 return new Promise(resolve=>server.stdout.once('data',d=>resolve(d.toString().trim())))
}
(async()=>{
 let url=await start()
 b=await chromium.launch({channel:'msedge',headless:true})
 let p=await b.newPage({viewport:{width:1230,height:900}})
 p.setDefaultTimeout(4000)
 p.on('pageerror',console.error)
 await p.goto(url)
 const click=txt=>p.getByRole('button',{name:txt,exact:true}).first().click()
 let chooser=p.waitForEvent('filechooser')
 await p.click('#choose')
 await (await chooser).setFiles('samples/sample.csv')
 await p.waitForSelector('tbody')
 await p.screenshot({path:'target/view.png'})
 assert.deepEqual(await p.locator('.metrics b').allTextContents(),['6','3','3'])
 for(let label of ['合格','不合格','全部']){
 await click(label)
 assert.equal(await p.locator('tbody tr').count(),label==='全部'?6:3)
 }
 async function download(i){
 let d=p.waitForEvent('download')
 await p.locator('a').nth(i).click()
 let file=await d
 assert.equal(file.suggestedFilename(),i?'invalid.csv':'valid.csv')
 const content=fs.readFileSync(await file.path(),'utf8')
 assert.equal(content.trim().split('\n').length,4)
 assert.ok(content.includes(i?'邮箱重复':'孙七,实习'))
 console.log(file.suggestedFilename(),content)
 }
 await download(0);await download(1)
 await click('历史记录');await click('查看详情')
 server.kill()
 url=await start()
 await p.goto(url);await click('历史记录');await click('查看详情')
 await download(1)
})().catch(e=>{console.error(e);process.exitCode=1}).finally(async()=>{server?.kill();await b?.close()})

