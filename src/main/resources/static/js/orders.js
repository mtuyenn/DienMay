(() => {
    'use strict';
    const cash = document.querySelector('[data-order-cash]');
    if (cash) {
        const change = document.querySelector('[data-order-change]');
        const updateCash = () => {
            const received = Number(cash.value), total = Number(cash.dataset.total);
            change.textContent = cash.value && received < total ? 'Chưa đủ tiền' : new Intl.NumberFormat('vi-VN').format(Math.max(0, received - total)) + ' đ';
        };
        cash.addEventListener('input', updateCash);
        updateCash();
    }
    const checkout = document.querySelector('[data-checkout-form]');
    if (checkout) {
        const payment = checkout.querySelector('#paymentMethod');
        const address = checkout.querySelector('#deliveryAddress');
        const paymentCards = checkout.querySelectorAll('[data-payment-card]');

        const syncPaymentCards = () => {
            if (!payment) return;
            paymentCards.forEach(card => {
                const val = card.dataset.paymentCard;
                const opt = Array.from(payment.options).find(o => o.value === val);
                const allowed = Boolean(opt && !opt.disabled && !opt.hidden);
                card.hidden = !allowed;
                card.classList.toggle('is-selected', allowed && payment.value === val);
            });
        };

        if (address) address.required = true;
        if (payment && (!payment.selectedOptions[0] || payment.selectedOptions[0].disabled)) {
            payment.value = 'COD';
        }
        paymentCards.forEach(card => card.addEventListener('click', () => {
            if (card.hidden || !payment) return;
            payment.value = card.dataset.paymentCard;
            syncPaymentCards();
        }));
        if (payment) payment.addEventListener('change', syncPaymentCards);
        syncPaymentCards();
    }
    document.querySelectorAll('[data-lock-submit]').forEach(form => form.addEventListener('submit', event => {
        if (!form.checkValidity()) return;
        if (form.dataset.submitting === 'true') { event.preventDefault(); return; }
        form.dataset.submitting = 'true';
        form.querySelectorAll('button[type="submit"]').forEach(button => { button.disabled = true; });
    }));
    const countdowns = document.querySelectorAll('[data-countdown]');
    const tick = () => countdowns.forEach(element => {
        const seconds = Math.max(0, Math.ceil((Number(element.dataset.expiresMillis) - Date.now()) / 1000));
        const hours = Math.floor(seconds / 3600), minutes = Math.floor(seconds % 3600 / 60);
        element.textContent = seconds ? `Còn ${hours} giờ ${minutes} phút ${seconds % 60} giây` : 'Đã đến hạn giữ hàng';
        if (!seconds) document.querySelectorAll('[data-pay-button]').forEach(button => { button.disabled = true; });
    });
    tick();
    if (countdowns.length) setInterval(tick, 1000);
    window.addEventListener('pageshow', event => { if (event.persisted) window.location.reload(); });
})();
