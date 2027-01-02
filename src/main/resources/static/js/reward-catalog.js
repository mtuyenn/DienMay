(() => {
    const type=document.getElementById('rewardType'), fields=document.querySelector('[data-voucher-fields]');
    if(!type||!fields)return;
    const value=document.getElementById('referenceValue'), points=document.getElementById('pointsCost'), photo=document.getElementById('photo');
    const sync=()=>{
        const voucher=type.value==='VOUCHER';fields.hidden=!voucher;fields.disabled=!voucher;
        value.max=voucher?'1000000':'250000';points.min=voucher?String(Math.max(1,Math.ceil(Number(value.value||0)/25))):'1';
        photo.required=!voucher&&photo.dataset.hasImage!=='true';
    };
    type.addEventListener('change',sync);value.addEventListener('input',sync);sync();
})();
