(() => {
    'use strict';
    document.querySelectorAll('form[data-confirm]').forEach(form => {
        form.addEventListener('submit', event => {
            if (form.dataset.submitting === 'true' || !window.confirm(form.dataset.confirm)) { event.preventDefault(); return; }
            form.dataset.submitting = 'true'; form.querySelectorAll('button[type="submit"]').forEach(button => button.disabled = true);
        });
    });
    const printButton = document.getElementById('print-invoice');
    if (printButton) printButton.addEventListener('click', () => window.print());
})();
