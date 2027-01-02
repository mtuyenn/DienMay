const test = require('node:test');
const assert = require('node:assert/strict');
const { parseAddress, formatAddress, attachPicker } = require('../../main/resources/static/js/address.js');
const catalog = require('../../main/resources/static/js/data/vietnam-addresses.json');
const hanoi = catalog.find(p => p.code === '01');
const hcm = catalog.find(p => p.code === '79');

function element(value = '') {
  return {
    value, hidden: false, disabled: false, required: false, dataset: {}, children: [], listeners: {}, textContent: '',
    classList: { add() {}, remove() {} },
    replaceChildren() { this.children = []; }, append(value) { this.children.push(value); },
    addEventListener(name, action) { this.listeners[name] = action; }, focus() { this.focused = true; }
  };
}
function mount({ required = true, full = '', disabled = false } = {}) {
  const names = ['province', 'ward', 'street', 'full', 'structured', 'preview', 'status', 'legacy', 'legacy-text', 'clear'];
  const fields = Object.fromEntries(names.map(name => [name, element()]));
  fields.full.value = full; fields.structured.value = String(required);
  const form = element();
  const root = {
    dataset: { required: String(required) }, ownerDocument: { createElement() { return element(); } },
    querySelector(selector) { return fields[selector.slice('[data-address-'.length, -1)]; },
    closest(selector) { return selector === 'form' ? form : disabled ? {} : null; }
  };
  attachPicker(root, catalog);
  return { fields, form, change(name, value) { fields[name].value = value; fields[name].listeners[name === 'street' ? 'input' : 'change'](); } };
}

test('catalog has 34 provinces and 3321 uniquely coded wards', () => {
  const wards = catalog.flatMap(p => p.wards);
  assert.equal(catalog.length, 34); assert.equal(wards.length, 3321);
  assert.equal(new Set(wards.map(w => w.code)).size, wards.length);
});
test('canonical stored address restores both selectors and the detailed street', () => {
  const full = '12 Nguyễn Tri Phương, Phường Ba Đình, Thành phố Hà Nội';
  const page = mount({ full });
  assert.equal(page.fields.province.value, '01'); assert.equal(page.fields.ward.value, '00004');
  assert.equal(page.fields.street.value, '12 Nguyễn Tri Phương'); assert.equal(page.fields.preview.textContent, full);
  assert.deepEqual(parseAddress(full, catalog), { provinceCode: '01', wardCode: '00004', street: '12 Nguyễn Tri Phương' });
});
test('changing province removes the previous ward and never keeps an obsolete full address', () => {
  const page = mount({ full: '12 Nguyễn Tri Phương, Phường Ba Đình, Thành phố Hà Nội' });
  page.change('province', '79');
  assert.equal(page.fields.ward.value, ''); assert.equal(page.fields.full.value, '');
  assert.equal(page.fields.ward.disabled, false);
  assert.equal(page.fields.ward.children.some(item => item.value === '00004'), false);
  page.change('ward', hcm.wards[0].code);
  assert.equal(page.fields.full.value, formatAddress('12 Nguyễn Tri Phương', hcm, hcm.wards[0]));
});
test('optional untouched legacy address is preserved until the customer edits or clears it', () => {
  const page = mount({ required: false, full: 'Địa chỉ cũ có quận/huyện' });
  assert.equal(page.fields.full.value, 'Địa chỉ cũ có quận/huyện');
  assert.equal(page.fields.structured.value, 'false'); assert.equal(page.fields.legacy.hidden, false);
  page.fields.clear.listeners.click();
  assert.equal(page.fields.full.value, ''); assert.equal(page.fields.structured.value, 'true');
  assert.equal(page.fields.province.required, false);
});
test('partial addresses cannot submit while the disabled pickup delivery group is ignored', () => {
  const page = mount(); page.change('province', '01'); page.change('street', '12A');
  let prevented = false;
  page.form.listeners.submit({ preventDefault() { prevented = true; } });
  assert.equal(prevented, true); assert.equal(page.fields.ward.focused, true);
  const pickup = mount({ disabled: true });
  pickup.form.listeners.submit({ preventDefault() { assert.fail('Pickup does not need a shipping address'); } });
});
test('street and preview remain literal text and rural addresses can include commas', () => {
  const full = formatAddress(' Ấp 1, tổ 2 ', hanoi, hanoi.wards[0]);
  assert.equal(parseAddress(full, catalog).street, 'Ấp 1, tổ 2');
  assert.equal(parseAddress('12A, Ba Đình, Hà Nội', catalog), null);
});
