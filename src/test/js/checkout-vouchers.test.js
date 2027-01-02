const test=require('node:test');const assert=require('node:assert/strict');
const {attach}=require('../../main/resources/static/js/checkout-vouchers.js');
function node(value=''){
    const classes=new Set(['d-none']);return {value,textContent:'',disabled:false,dataset:{},handlers:{},
        addEventListener(name,handler){this.handlers[name]=handler;},getAttribute(){return '5000000';},
        classList:{add(c){classes.add(c);},remove(c){classes.delete(c);},contains(c){return classes.has(c);}}};
}
function fixture(fetcher){
    const ids={};for(const id of ['voucherCode','applyVoucherBtn','clearVoucherBtn','checkoutFinalTotal','voucherFeedback','voucherDiscountRow','voucherDiscountVal'])ids['#'+id]=node();
    ids['[name="placeToken"]']=node('token');const picks=[node(),node()];picks[0].dataset.voucherPick='LP-FIRST';picks[1].dataset.voucherPick='LP-SECOND';
    attach({querySelector:s=>ids[s],querySelectorAll:()=>picks},fetcher);return {ids,picks};
}
const response=(code,discount)=>({ok:true,json:async()=>({valid:true,code,message:'Đã áp dụng một mã',discountAmount:discount,finalTotal:5000000-discount})});
test('choosing another voucher replaces the input and discount instead of adding discounts',async()=>{
    const requests=[];const {ids,picks}=fixture(async url=>{requests.push(url);return response(url.includes('FIRST')?'LP-FIRST':'LP-SECOND',url.includes('FIRST')?100000:300000);});
    await picks[0].handlers.click();assert.equal(ids['#voucherCode'].value,'LP-FIRST');
    await picks[1].handlers.click();assert.equal(ids['#voucherCode'].value,'LP-SECOND');assert.equal(ids['#checkoutFinalTotal'].textContent,'4.700.000₫');
    ids['#clearVoucherBtn'].handlers.click();assert.equal(ids['#voucherCode'].value,'');assert.equal(ids['#checkoutFinalTotal'].textContent,'5.000.000₫');assert.equal(requests.length,2);
});
test('changing the code invalidates the old preview and ignores late responses',async()=>{
    let resolve;const {ids}=fixture(()=>new Promise(r=>{resolve=r;}));ids['#voucherCode'].value='OLD123';const pending=ids['#applyVoucherBtn'].handlers.click();
    ids['#voucherCode'].value='NEW123';ids['#voucherCode'].handlers.input();resolve(response('OLD123',1000000));await pending;
    assert.equal(ids['#voucherCode'].value,'NEW123');assert.equal(ids['#checkoutFinalTotal'].textContent,'5.000.000₫');assert.equal(ids['#voucherDiscountRow'].classList.contains('d-none'),true);
});
test('combined codes are rejected and failed requests cannot leave an old discount visible',async()=>{
    let count=0;const {ids}=fixture(async()=>{count++;throw new Error('offline');});ids['#voucherCode'].value='AAA,BBB';await ids['#applyVoucherBtn'].handlers.click();assert.equal(count,0);
    ids['#voucherCode'].value='AAA123';await ids['#applyVoucherBtn'].handlers.click();assert.equal(ids['#voucherDiscountRow'].classList.contains('d-none'),true);assert.equal(ids['#applyVoucherBtn'].disabled,false);
});
