(() => {
    'use strict';
    const attach = (root, fetcher) => {
        const input=root.querySelector('#voucherCode'), button=root.querySelector('#applyVoucherBtn'), total=root.querySelector('#checkoutFinalTotal');
        if(!input||!button||!total)return;
        const feedback=root.querySelector('#voucherFeedback'), row=root.querySelector('#voucherDiscountRow'), amount=root.querySelector('#voucherDiscountVal');
        let revision=0;
        const money=value=>Math.round(Number(value||0)).toLocaleString('vi-VN')+'₫';
        const reset=()=>{revision++;row.classList.add('d-none');total.textContent=money(total.getAttribute('data-base-total'));feedback.textContent='';button.disabled=false;};
        const apply=async()=>{
            reset();const code=input.value.trim().toUpperCase();input.value=code;
            if(!code)return;
            if(!/^[A-Z0-9_-]{4,40}$/.test(code)){feedback.textContent='Mỗi đơn chỉ được dùng 1 mã; không ghép nhiều mã.';feedback.className='small mt-1 text-danger';return;}
            const current=revision;button.disabled=true;
            try{
                const token=root.querySelector('[name="placeToken"]').value;
                const response=await fetcher('/checkout/voucher-preview?code='+encodeURIComponent(code)+'&placeToken='+encodeURIComponent(token),{headers:{Accept:'application/json'}});
                if(!response.ok)throw new Error();const data=await response.json();
                if(current!==revision)return;
                feedback.textContent=data.message;feedback.className='small mt-1 '+(data.valid?'text-success fw-semibold':'text-danger');
                if(data.valid){input.value=data.code;row.classList.remove('d-none');amount.textContent='-'+money(data.discountAmount);total.textContent=money(data.finalTotal);}
            }catch(error){if(current===revision){feedback.textContent='Không thể kiểm tra mã lúc này. Vui lòng thử lại.';feedback.className='small mt-1 text-danger';}}
            finally{if(current===revision)button.disabled=false;}
        };
        button.addEventListener('click',apply);input.addEventListener('input',reset);
        root.querySelector('#clearVoucherBtn').addEventListener('click',()=>{input.value='';reset();});
        root.querySelectorAll('[data-voucher-pick]').forEach(pick=>pick.addEventListener('click',()=>{input.value=pick.dataset.voucherPick;return apply();}));
        if(input.value.trim())apply();
    };
    if(typeof module!=='undefined'&&module.exports){module.exports={attach};return;}
    attach(document,window.fetch.bind(window));
})();
