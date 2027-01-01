(() => {
    const slides = [...document.querySelectorAll('.campaign-slide')];
    const controls = document.querySelector('.campaign-controls');
    if (controls) {
        const dots = [...controls.querySelectorAll('.campaign-dot')];
        let current = 0;

        function showSlide(index) {
            slides[current].hidden = true;
            dots[current].setAttribute('aria-pressed', 'false');
            current = (index + slides.length) % slides.length;
            slides[current].hidden = false;
            dots[current].setAttribute('aria-pressed', 'true');
        }

        dots.forEach((dot, index) => dot.addEventListener('click', () => showSlide(index)));
        controls.querySelectorAll('[data-step]').forEach(button => {
            button.addEventListener('click', () => showSlide(current + Number(button.dataset.step)));
        });

        const campaign = controls.closest('.campaign');
        const reduceMotion = window.matchMedia('(prefers-reduced-motion: reduce)');
        let timer;
        function schedule() {
            clearInterval(timer);
            if (document.hidden || reduceMotion.matches || campaign.matches(':hover, :focus-within')) return;
            timer = setInterval(() => showSlide(current + 1), 8000);
        }
        campaign.addEventListener('mouseenter', () => clearInterval(timer));
        campaign.addEventListener('mouseleave', schedule);
        campaign.addEventListener('focusin', () => clearInterval(timer));
        campaign.addEventListener('focusout', () => requestAnimationFrame(schedule));
        document.addEventListener('visibilitychange', schedule);
        reduceMotion.addEventListener('change', schedule);
        schedule();
    }

    // Đồng hồ đếm ngược khung giờ Flash Sale trong ngày (đến 23:59:59)
    const countdownEl = document.querySelector('#flashCountdown strong');
    if (countdownEl) {
        const pad = (n) => String(n).padStart(2, '0');
        function tickCountdown() {
            const now = new Date();
            const end = new Date(now);
            end.setHours(23, 59, 59, 999);
            const diff = Math.max(0, Math.floor((end - now) / 1000));
            const h = Math.floor(diff / 3600);
            const m = Math.floor((diff % 3600) / 60);
            const s = diff % 60;
            countdownEl.textContent = `${pad(h)}:${pad(m)}:${pad(s)}`;
        }
        tickCountdown();
        setInterval(tickCountdown, 1000);
    }

    const grid = document.querySelector('.home-grid');
    if (!grid) return;

    const filters = document.querySelectorAll('.home-filters button');
    const cards = [...grid.children];
    const more = document.querySelector('.home-more');
    const empty = document.querySelector('.home-filter-empty');
    let filtered = cards;
    let pages = 1;

    function render() {
        const pageSize = Number(getComputedStyle(grid).getPropertyValue('--page-size')) || 12;
        const limit = pages * pageSize;
        filtered.forEach((card, i) => { card.hidden = i >= limit; });
        more.hidden = filtered.length <= limit;
        empty.hidden = filtered.length > 0;
    }

    function matchesFilter(card, key) {
        if (!key) return true;
        if (key === '__flash') return card.dataset.hasDeal === 'true';
        if (key === '__giadung') return card.dataset.hasDeal === 'true' && card.dataset.giadung === 'true';
        return card.dataset.category === key;
    }

    filters.forEach(button => {
        button.addEventListener('click', () => {
            filters.forEach(item => item.setAttribute('aria-pressed', String(item === button)));
            const key = button.dataset.filter;
            filtered.forEach(card => { card.hidden = true; });
            filtered = cards.filter(card => matchesFilter(card, key));
            pages = 1;
            render();
        });
    });
    more.addEventListener('click', () => {
        const firstNew = filtered.find(card => card.hidden);
        pages++;
        render();
        firstNew?.querySelector('a')?.focus({preventScroll: true});
    });
    new ResizeObserver(render).observe(grid);
    render();
})();
