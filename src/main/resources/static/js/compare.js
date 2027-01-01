(function () {
    'use strict';

    var STORAGE_KEY = 'dmnn_compare_v1';
    var MAX_ITEMS = 4;

    function loadItems() {
        try {
            var raw = localStorage.getItem(STORAGE_KEY);
            if (!raw) return [];
            var arr = JSON.parse(raw);
            if (!Array.isArray(arr)) return [];
            return arr.filter(function (it) { return it && it.id; }).slice(0, MAX_ITEMS);
        } catch (e) {
            return [];
        }
    }

    function saveItems(items) {
        try {
            localStorage.setItem(STORAGE_KEY, JSON.stringify(items.slice(0, MAX_ITEMS)));
        } catch (e) {
            // ignore quota errors
        }
    }

    function fmtVnd(v) {
        var n = Number(v || 0);
        if (!isFinite(n) || n <= 0) return '';
        return Math.round(n).toLocaleString('vi-VN') + '₫';
    }

    function injectStyles() {
        if (document.getElementById('dmnnCompareStyles')) return;
        var css = [
            '.dmnn-cmp-check{display:inline-flex;align-items:center;gap:6px;font-size:13px;font-weight:600;color:#334155;cursor:pointer;user-select:none;padding:5px 8px;border-radius:8px;transition:background .15s,color .15s}',
            '.dmnn-cmp-check:hover{background:#eff6ff;color:#0046be}',
            '.dmnn-cmp-check input[type="checkbox"]{width:16px;height:16px;accent-color:#0046be;cursor:pointer;margin:0;border-radius:4px}',
            '.dmnn-cmp-check.is-selected{color:#0046be;background:#eff6ff}',
            '.dmnn-cmp-check-pdp{border:1px solid #dbe4f0;background:#fff;padding:4px 10px;border-radius:999px;font-size:12.5px}',
            '.dmnn-cmp-tray{position:fixed;left:0;right:0;bottom:0;z-index:1040;background:#fff;border-top:1px solid #dbe4f0;box-shadow:0 -8px 30px rgba(15,23,42,.14);transition:transform .22s ease;font-family:inherit}',
            '.dmnn-cmp-tray.is-collapsed .dmnn-cmp-tray-body{display:none}',
            '.dmnn-cmp-chevron{position:absolute;top:-22px;left:50%;transform:translateX(-50%);width:54px;height:22px;background:#fff;border:1px solid #dbe4f0;border-bottom:none;border-radius:10px 10px 0 0;display:flex;align-items:center;justify-content:center;cursor:pointer;color:#334155;box-shadow:0 -4px 10px rgba(15,23,42,.06)}',
            '.dmnn-cmp-chevron:hover{color:#0046be}',
            '.dmnn-cmp-tray-inner{max-width:1200px;margin:0 auto;padding:12px 18px 14px}',
            '.dmnn-cmp-tray-top{display:flex;align-items:center;justify-content:space-between;gap:12px;flex-wrap:wrap}',
            '.dmnn-cmp-count{font-size:14px;font-weight:700;color:#0f172a;display:flex;align-items:center;gap:10px}',
            '.dmnn-cmp-clear{background:none;border:none;color:#64748b;font-size:12.5px;font-weight:600;cursor:pointer;text-decoration:underline;padding:0}',
            '.dmnn-cmp-clear:hover{color:#dc2626}',
            '.dmnn-cmp-go{background:#0046be;color:#fff;border:none;border-radius:8px;padding:9px 22px;font-size:14px;font-weight:700;cursor:pointer;text-decoration:none;display:inline-flex;align-items:center;gap:6px;transition:background .15s}',
            '.dmnn-cmp-go:hover{background:#003399;color:#fff}',
            '.dmnn-cmp-go.is-disabled{background:#cbd5e1;color:#64748b;pointer-events:none}',
            '.dmnn-cmp-slots{display:grid;grid-template-columns:repeat(4,minmax(0,1fr));gap:12px;margin-top:12px}',
            '.dmnn-cmp-slot{position:relative;border:1px solid #e2e8f0;border-radius:10px;padding:8px 10px;background:#fff;display:flex;align-items:center;gap:10px;min-height:66px}',
            '.dmnn-cmp-slot.is-empty{border:1.5px dashed #cbd5e1;background:#f8fafc;justify-content:center;color:#94a3b8;font-size:20px;font-weight:400}',
            '.dmnn-cmp-thumb{width:50px;height:50px;object-fit:contain;flex-shrink:0;border-radius:6px;background:#f8fafc;padding:2px}',
            '.dmnn-cmp-info{min-width:0;flex:1}',
            '.dmnn-cmp-name{font-size:12.5px;font-weight:600;color:#0046be;display:-webkit-box;-webkit-line-clamp:2;-webkit-box-orient:vertical;overflow:hidden;line-height:1.3;text-decoration:none}',
            '.dmnn-cmp-name:hover{text-decoration:underline}',
            '.dmnn-cmp-price{font-size:12px;font-weight:700;color:#d70018;margin-top:2px}',
            '.dmnn-cmp-rm{position:absolute;top:-8px;right:-8px;width:22px;height:22px;border-radius:50%;border:1.5px solid #334155;background:#fff;color:#0f172a;font-size:14px;line-height:1;display:flex;align-items:center;justify-content:center;cursor:pointer;padding:0}',
            '.dmnn-cmp-rm:hover{background:#dc2626;border-color:#dc2626;color:#fff}',
            '.dmnn-cmp-toast{position:fixed;bottom:135px;left:50%;transform:translateX(-50%);background:#0f172a;color:#fff;padding:8px 16px;border-radius:999px;font-size:13px;font-weight:600;z-index:1060;box-shadow:0 8px 20px rgba(0,0,0,.22)}',
            '@media (max-width: 767px){.dmnn-cmp-tray{bottom:62px}.dmnn-cmp-slots{grid-template-columns:repeat(2,minmax(0,1fr));gap:8px}.dmnn-cmp-slot{min-height:56px;padding:6px 8px}.dmnn-cmp-thumb{width:38px;height:38px}}'
        ].join('');
        var style = document.createElement('style');
        style.id = 'dmnnCompareStyles';
        style.textContent = css;
        document.head.appendChild(style);
    }

    function showNotice(msg) {
        var old = document.getElementById('dmnnCmpToast');
        if (old) old.remove();
        var el = document.createElement('div');
        el.id = 'dmnnCmpToast';
        el.className = 'dmnn-cmp-toast';
        el.textContent = msg;
        document.body.appendChild(el);
        setTimeout(function () { if (el.parentNode) el.remove(); }, 2600);
    }

    var collapsed = false;

    function renderTray(items) {
        var isComparePage = window.location.pathname === '/products/compare';
        var tray = document.getElementById('dmnnCompareTray');
        if (isComparePage || items.length === 0) {
            if (tray) tray.remove();
            return;
        }
        if (!tray) {
            tray = document.createElement('div');
            tray.id = 'dmnnCompareTray';
            tray.className = 'dmnn-cmp-tray no-print';
            document.body.appendChild(tray);
        }
        tray.classList.toggle('is-collapsed', collapsed);

        var ids = items.map(function (it) { return it.id; }).join(',');
        var canGo = items.length >= 2;

        tray.innerHTML = '';

        var chev = document.createElement('button');
        chev.type = 'button';
        chev.className = 'dmnn-cmp-chevron';
        chev.setAttribute('aria-label', collapsed ? 'Mở thanh so sánh' : 'Thu gọn thanh so sánh');
        chev.innerHTML = '<span class="material-symbols-outlined" style="font-size:18px">' + (collapsed ? 'expand_less' : 'expand_more') + '</span>';
        chev.addEventListener('click', function () {
            collapsed = !collapsed;
            renderTray(loadItems());
        });
        tray.appendChild(chev);

        var inner = document.createElement('div');
        inner.className = 'dmnn-cmp-tray-inner';

        var top = document.createElement('div');
        top.className = 'dmnn-cmp-tray-top';

        var countWrap = document.createElement('div');
        countWrap.className = 'dmnn-cmp-count';
        var countText = document.createElement('span');
        countText.textContent = 'Đang so sánh ' + items.length + ' / ' + MAX_ITEMS + ' sản phẩm';
        countWrap.appendChild(countText);

        var clearBtn = document.createElement('button');
        clearBtn.type = 'button';
        clearBtn.className = 'dmnn-cmp-clear';
        clearBtn.textContent = 'Xóa tất cả';
        clearBtn.addEventListener('click', function () {
            saveItems([]);
            syncAll();
        });
        countWrap.appendChild(clearBtn);
        top.appendChild(countWrap);

        var goLink = document.createElement('a');
        goLink.className = 'dmnn-cmp-go' + (canGo ? '' : ' is-disabled');
        goLink.href = canGo ? ('/products/compare?ids=' + encodeURIComponent(ids)) : '#';
        goLink.textContent = canGo ? 'So sánh ngay' : 'Chọn thêm 1 sản phẩm';
        top.appendChild(goLink);
        inner.appendChild(top);

        var body = document.createElement('div');
        body.className = 'dmnn-cmp-tray-body';
        var slots = document.createElement('div');
        slots.className = 'dmnn-cmp-slots';

        for (var i = 0; i < MAX_ITEMS; i++) {
            var it = items[i];
            var slot = document.createElement('div');
            if (!it) {
                slot.className = 'dmnn-cmp-slot is-empty';
                slot.textContent = '+';
                slot.title = 'Tích chọn thêm sản phẩm để so sánh';
            } else {
                slot.className = 'dmnn-cmp-slot';
                if (it.imageUrl) {
                    var img = document.createElement('img');
                    img.className = 'dmnn-cmp-thumb';
                    img.src = it.imageUrl;
                    img.alt = it.name || '';
                    slot.appendChild(img);
                }
                var info = document.createElement('div');
                info.className = 'dmnn-cmp-info';
                var link = document.createElement('a');
                link.className = 'dmnn-cmp-name';
                link.href = '/products/' + encodeURIComponent(it.id);
                link.textContent = it.name || ('Sản phẩm #' + it.id);
                info.appendChild(link);
                if (it.price) {
                    var pr = document.createElement('div');
                    pr.className = 'dmnn-cmp-price';
                    pr.textContent = fmtVnd(it.price);
                    info.appendChild(pr);
                }
                slot.appendChild(info);

                var rm = document.createElement('button');
                rm.type = 'button';
                rm.className = 'dmnn-cmp-rm';
                rm.setAttribute('aria-label', 'Bỏ khỏi so sánh');
                rm.textContent = '×';
                (function (removeId) {
                    rm.addEventListener('click', function () {
                        var next = loadItems().filter(function (x) { return String(x.id) !== String(removeId); });
                        saveItems(next);
                        syncAll();
                    });
                })(it.id);
                slot.appendChild(rm);
            }
            slots.appendChild(slot);
        }
        body.appendChild(slots);
        inner.appendChild(body);
        tray.appendChild(inner);
    }

    function syncCheckboxes(items) {
        var idSet = new Set(items.map(function (it) { return String(it.id); }));
        document.querySelectorAll('[data-compare-toggle]').forEach(function (input) {
            var id = String(input.getAttribute('data-id') || '');
            var checked = idSet.has(id);
            input.checked = checked;
            var label = input.closest('.dmnn-cmp-check');
            if (label) label.classList.toggle('is-selected', checked);
        });
    }

    function syncAll() {
        var items = loadItems();
        // Refresh names saved before a catalog rename without losing the selection.
        const current = new Map(items.map(item => [String(item.id), item]));
        let changed = false;
        document.querySelectorAll('[data-compare-toggle][data-name]').forEach(input => {
            const item = current.get(input.dataset.id);
            if (item && input.dataset.name && item.name !== input.dataset.name) {
                item.name = input.dataset.name;
                changed = true;
            }
        });
        if (changed) saveItems(items);
        syncCheckboxes(items);
        renderTray(items);
    }

    function handleToggle(input) {
        var id = String(input.getAttribute('data-id') || '');
        if (!id) return;
        var items = loadItems();
        var idx = items.findIndex(function (x) { return String(x.id) === id; });
        if (input.checked) {
            if (idx === -1) {
                if (items.length >= MAX_ITEMS) {
                    input.checked = false;
                    showNotice('Bạn chỉ có thể so sánh tối đa ' + MAX_ITEMS + ' sản phẩm cùng lúc.');
                    return;
                }
                items.push({
                    id: id,
                    name: input.getAttribute('data-name') || '',
                    price: input.getAttribute('data-price') || '',
                    imageUrl: input.getAttribute('data-image') || '',
                    brand: input.getAttribute('data-brand') || '',
                    category: input.getAttribute('data-category') || ''
                });
                collapsed = false;
                saveItems(items);
            }
        } else if (idx !== -1) {
            items.splice(idx, 1);
            saveItems(items);
        }
        syncAll();
    }

    // API công khai để trang /products/compare đồng bộ khi xóa 1 sản phẩm hoặc xóa tất cả
    window.DMNNCompare = {
        remove: function (id) {
            var next = loadItems().filter(function (x) { return String(x.id) !== String(id); });
            saveItems(next);
            return next;
        },
        clear: function () {
            saveItems([]);
        },
        getIds: function () {
            return loadItems().map(function (x) { return x.id; });
        }
    };

    document.addEventListener('DOMContentLoaded', function () {
        injectStyles();
        document.addEventListener('change', function (e) {
            var target = e.target;
            if (target && target.matches && target.matches('[data-compare-toggle]')) {
                handleToggle(target);
            }
        });
        syncAll();
    });
})();
