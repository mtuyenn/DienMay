const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');
const script = fs.readFileSync(path.join(__dirname, '../../main/resources/static/js/rewards.js'), 'utf8');

function mount(initial) {
  const fields = { hidden: false, disabled: false };
  let selected = initial;
  const methods = ['DELIVERY', 'PICKUP'].map(value => ({
    value, addEventListener(event, action) { this.change = action; }
  }));
  const form = {
    querySelector(selector) {
      if (selector === '[data-reward-shipping-fields]') return fields;
      if (selector === '[name="deliveryMethod"]:checked') return methods.find(r => r.value === selected);
      return null;
    },
    querySelectorAll() { return methods; }
  };
  vm.runInNewContext(script, { document: { querySelector() { return form; } } });
  return { fields, select(value) { selected = value; methods.find(r => r.value === value).change(); } };
}

test('home delivery displays and enables recipient fields', () => {
  const { fields } = mount('DELIVERY');
  assert.equal(fields.hidden, false);
  assert.equal(fields.disabled, false);
});
test('pickup disables hidden fields so required address does not block the form', () => {
  const page = mount('DELIVERY'); page.select('PICKUP');
  assert.equal(page.fields.hidden, true);
  assert.equal(page.fields.disabled, true);
  page.select('DELIVERY');
  assert.equal(page.fields.hidden, false);
  assert.equal(page.fields.disabled, false);
});
test('the script is safe on pages without a delivery form', () => {
  assert.doesNotThrow(() => vm.runInNewContext(script, { document: { querySelector() { return null; } } }));
});
