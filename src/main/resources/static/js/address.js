(() => {
    'use strict';
    const parseAddress = (full, provinces) => {
        const value = (full || '').trim().normalize('NFC');
        for (const province of provinces) {
            const suffix = ', ' + province.name;
            if (!value.endsWith(suffix)) continue;
            const rest = value.slice(0, -suffix.length);
            for (const ward of province.wards) {
                const ending = ', ' + ward.name;
                if (rest.endsWith(ending)) return { provinceCode: province.code, wardCode: ward.code, street: rest.slice(0, -ending.length) };
            }
        }
        return null;
    };
    const formatAddress = (street, province, ward) => province && ward && street.trim() ? street.trim() + ', ' + ward.name + ', ' + province.name : '';

    const attachPicker = (root, provinces) => {
        const province = root.querySelector('[data-address-province]');
        const ward = root.querySelector('[data-address-ward]');
        const street = root.querySelector('[data-address-street]');
        const full = root.querySelector('[data-address-full]');
        const structured = root.querySelector('[data-address-structured]');
        const preview = root.querySelector('[data-address-preview]');
        const status = root.querySelector('[data-address-status]');
        const legacy = root.querySelector('[data-address-legacy]');
        const required = root.dataset.required === 'true';
        const original = full.value || '';
        const hadParts = Boolean(province.dataset.selectedCode || ward.dataset.selectedCode || street.value);
        const saved = hadParts ? { provinceCode: province.dataset.selectedCode, wardCode: ward.dataset.selectedCode, street: street.value } : parseAddress(original, provinces);
        const options = (select, values, label, selected) => {
            select.replaceChildren();
            for (const value of [{ code: '', name: label }, ...values]) {
                const item = root.ownerDocument.createElement('option');
                item.value = value.code; item.textContent = value.name; select.append(item);
            }
            select.value = values.some(value => value.code === selected) ? selected : '';
        };
        const currentProvince = () => provinces.find(item => item.code === province.value);
        const updateWards = selected => {
            const item = currentProvince();
            options(ward, item ? item.wards : [], item ? 'Chọn phường/xã' : 'Chọn tỉnh/thành trước', selected);
            ward.disabled = !item;
        };
        const sync = touched => {
            const selectedProvince = currentProvince();
            const selectedWard = selectedProvince && selectedProvince.wards.find(item => item.code === ward.value);
            const hasParts = Boolean(province.value || ward.value || street.value.trim());
            const complete = formatAddress(street.value, selectedProvince, selectedWard);
            if (touched || hasParts) {
                structured.value = 'true'; full.value = complete; legacy.hidden = true;
            }
            province.required = required || hasParts;
            ward.required = required || hasParts;
            street.required = required || hasParts;
            preview.textContent = complete;
            preview.hidden = !complete;
            status.textContent = complete ? 'Địa chỉ nhận hàng đã đầy đủ.' : 'Chọn tỉnh/thành, phường/xã rồi nhập số nhà, tên đường.';
            status.classList.remove('is-error');
        };
        options(province, provinces, 'Chọn tỉnh/thành phố', saved && saved.provinceCode);
        province.disabled = false;
        updateWards(saved && saved.wardCode);
        if (saved) street.value = saved.street;
        if (original && !saved && !hadParts) {
            legacy.hidden = false;
            root.querySelector('[data-address-legacy-text]').textContent = original;
        }
        sync(false);
        province.addEventListener('change', () => { updateWards(''); sync(true); });
        ward.addEventListener('change', () => sync(true));
        street.addEventListener('input', () => sync(true));
        const clear = root.querySelector('[data-address-clear]');
        if (clear) clear.addEventListener('click', () => { province.value = ''; updateWards(''); street.value = ''; sync(true); });
        const form = root.closest('form');
        if (form) form.addEventListener('submit', event => {
            if (root.closest('fieldset[disabled]')) return;
            const needsAddress = required || province.value || ward.value || street.value.trim();
            if (!needsAddress) return;
            if (!full.value || !province.value || !ward.value || !street.value.trim()) {
                event.preventDefault(); status.textContent = 'Vui lòng chọn đầy đủ tỉnh/thành, phường/xã và nhập địa chỉ cụ thể.'; status.classList.add('is-error');
                (!province.value ? province : !ward.value ? ward : street).focus();
            }
        });
    };
    if (typeof module !== 'undefined' && module.exports) { module.exports = { parseAddress, formatAddress, attachPicker }; return; }
    const roots = document.querySelectorAll('[data-vn-address]');
    if (!roots.length) return;
    let pending;
    const load = () => {
        if (!pending) pending = fetch('/js/data/vietnam-addresses.json', { credentials: 'same-origin' })
            .then(response => { if (!response.ok) throw new Error(); return response.json(); })
            .catch(error => { pending = null; throw error; });
        return pending;
    };
    roots.forEach(root => {
        const retry = root.querySelector('[data-address-retry]');
        const start = () => {
            retry.hidden = true;
            load().then(data => attachPicker(root, data)).catch(() => {
                const status = root.querySelector('[data-address-status]');
                status.textContent = 'Chưa tải được danh mục địa chỉ. Vui lòng bấm tải lại.'; status.classList.add('is-error'); retry.hidden = false;
            });
        };
        retry.addEventListener('click', start); start();
    });
})();
