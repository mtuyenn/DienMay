const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const vm = require('node:vm');
const path = require('node:path');

const ordersJs = fs.readFileSync(path.join(__dirname, '../../main/resources/static/js/orders.js'), 'utf8');

function makeClassList() {
  const set = new Set();
  return {
    toggle(cls, force) { if (force) set.add(cls); else set.delete(cls); },
    contains(cls) { return set.has(cls); }
  };
}

function makeEl(extra = {}) {
  const handlers = {};
  return {
    hidden: false,
    disabled: false,
    required: false,
    dataset: {},
    classList: makeClassList(),
    addEventListener(type, fn) { handlers[type] = fn; },
    fire(type, evt = {}) { if (handlers[type]) handlers[type](evt); },
    querySelector() { return null; },
    ...extra
  };
}

function mountCheckout({ includeOnlineOption, includeOnlineCard = includeOnlineOption }) {
  const options = [
    makeEl({ value: 'COD' }),
    makeEl({ value: 'PAY_AT_STORE' }),
    ...(includeOnlineOption ? [makeEl({ value: 'ONLINE' })] : [])
  ];
  const payment = makeEl({
    value: 'COD',
    options,
    get selectedOptions() {
      const found = options.find(o => o.value === this.value);
      return found ? [found] : [];
    }
  });
  const delivery = makeEl({ value: 'DELIVERY' });
  const address = makeEl({ value: '' });
  const addressGroup = makeEl();
  const branchGroup = makeEl();
  const branchSelect = makeEl({ value: '1' });
  const autoBranchNote = makeEl();
  const deliveryTabs = [
    makeEl({ dataset: { deliveryTab: 'DELIVERY' } }),
    makeEl({ dataset: { deliveryTab: 'PICKUP' } })
  ];
  const paymentCards = [
    makeEl({ dataset: { paymentCard: 'COD' } }),
    makeEl({ dataset: { paymentCard: 'PAY_AT_STORE' } }),
    ...(includeOnlineCard ? [makeEl({ dataset: { paymentCard: 'ONLINE' } })] : [])
  ];
  const checkout = {
    querySelector(sel) {
      return {
        '#deliveryType': delivery,
        '#paymentMethod': payment,
        '#deliveryAddress': address,
        '[data-address-group]': addressGroup,
        '[data-branch-group]': branchGroup,
        '#branchId': branchSelect,
        '[data-auto-branch-note]': autoBranchNote
      }[sel] || null;
    },
    querySelectorAll(sel) {
      if (sel === '[data-delivery-tab]') return deliveryTabs;
      if (sel === '[data-payment-card]') return paymentCards;
      return [];
    }
  };
  const document = {
    querySelector(sel) { return sel === '[data-checkout-form]' ? checkout : null; },
    querySelectorAll() { return []; }
  };
  const window = makeEl();
  vm.runInNewContext(ordersJs, { document, window, Intl, setInterval() {} });
  return { delivery, payment, deliveryTabs, paymentCards };
}

test('checkout JS keeps ONLINE hidden and never re-enables it when option is omitted', () => {
  const { delivery, payment, deliveryTabs, paymentCards } = mountCheckout({
    includeOnlineOption: false,
    includeOnlineCard: true
  });
  const onlineCard = paymentCards.find(c => c.dataset.paymentCard === 'ONLINE');
  assert.equal(payment.value, 'COD');
  assert.equal(onlineCard.hidden, true);

  deliveryTabs[1].fire('click');
  assert.equal(delivery.value, 'PICKUP');
  assert.equal(payment.value, 'PAY_AT_STORE');
  assert.equal(onlineCard.hidden, true);

  onlineCard.fire('click');
  assert.equal(payment.value, 'PAY_AT_STORE');
});

test('checkout JS allows ONLINE selection only when option is rendered', () => {
  const { payment, paymentCards } = mountCheckout({ includeOnlineOption: true });
  const onlineCard = paymentCards.find(c => c.dataset.paymentCard === 'ONLINE');
  assert.equal(onlineCard.hidden, false);
  onlineCard.fire('click');
  assert.equal(payment.value, 'ONLINE');
  assert.equal(onlineCard.classList.contains('is-selected'), true);
});
