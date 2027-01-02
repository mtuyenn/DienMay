(() => {
    'use strict';
    const form = document.querySelector('[data-reward-delivery]');
    if (!form) return;
    const fields = form.querySelector('[data-reward-shipping-fields]');
    if (!fields) return;
    const methods = form.querySelectorAll('[name="deliveryMethod"]');
    const sync = () => {
        const selected = form.querySelector('[name="deliveryMethod"]:checked');
        const shipping = selected && selected.value === 'DELIVERY';
        fields.hidden = !shipping;
        fields.disabled = !shipping;
    };
    methods.forEach(radio => radio.addEventListener('change', sync));
    sync();
})();
