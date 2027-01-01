const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const vm = require('node:vm');
const path = require('node:path');

const template = fs.readFileSync(path.join(__dirname, '../../main/resources/templates/inventory/receipts/detail.html'), 'utf8');
const script = template.match(/<script[^>]*>([^]*?)<\/script>/)[1];

function element() {
  const handlers = {};
  return {
    addEventListener(type, listener) { handlers[type] = listener; },
    fire(type, data = {}) {
      let allowed = true;
      handlers[type]({ ...data, preventDefault() { allowed = false; } });
      return allowed;
    }
  };
}

function signatureForm() {
  const clear = element(), input = { value: '' };
  const canvas = {
    ...element(), width: 420, height: 140, setPointerCapture() {},
    getBoundingClientRect: () => ({ left: 0, top: 0, width: 300, height: 140 }),
    getContext: () => ({ beginPath() {}, moveTo() {}, lineTo() {}, stroke() {}, clearRect() {} }),
    toDataURL: type => 'data:' + type + ';base64,test'
  };
  const nodes = { '.sig-canvas': canvas, '.sig-clear-btn': clear, '.sig-data-input': input };
  return { ...element(), canvas, clear, input, querySelector: selector => nodes[selector] };
}

function loadDraft() {
  const forms = [signatureForm(), signatureForm()];
  const kind = { ...element(), value: 'PHOTO' };
  const file = { setAttribute(k, v) { this[k] = v; }, removeAttribute(k) { delete this[k]; } };
  const document = {
    ...element(), querySelectorAll: () => forms,
    getElementById: id => ({ 'att-kind': kind, 'att-file': file })[id]
  };
  const window = element();
  vm.runInNewContext(script, { document, window, alert() {} });
  return { forms, document, window, kind, file };
}

test('PDF selection is available for supplier documents without forcing the camera', () => {
  const { kind, file } = loadDraft();
  assert.equal(file.capture, 'environment');
  assert.doesNotMatch(file.accept, /pdf/);
  kind.value = 'DOCUMENT';
  kind.fire('change');
  assert.equal(file.capture, undefined);
  assert.match(file.accept, /application\/pdf/);
});

test('a tap cannot sign and clearing the pad removes unsaved ink', () => {
  const { forms: [a, b], document, window } = loadDraft();
  const point = { clientX: 20, clientY: 30, pointerId: 1, isPrimary: true };
  assert.equal(a.fire('submit'), false);
  a.canvas.fire('pointerdown', point);
  a.canvas.fire('pointermove', point);
  assert.equal(a.fire('submit'), false);
  a.canvas.fire('pointermove', { ...point, clientX: 60 });
  a.canvas.fire('pointerup');
  assert.equal(document.fire('submit', { target: b }), false);
  assert.equal(window.fire('beforeunload'), false);
  a.clear.fire('click');
  assert.equal(a.fire('submit'), false);
  assert.equal(window.fire('beforeunload'), true);
  b.canvas.fire('pointerdown', point);
  b.canvas.fire('pointermove', { ...point, clientY: 75 });
  b.canvas.fire('pointerup');
  assert.equal(document.fire('submit', { target: b }), true);
  assert.equal(b.fire('submit'), true);
  assert.match(b.input.value, /^data:image\/png;base64,/);
  assert.equal(a.input.value, '');
  assert.equal(window.fire('beforeunload'), true);
});
