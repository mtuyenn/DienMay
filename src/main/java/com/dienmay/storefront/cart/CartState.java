package com.dienmay.storefront.cart;
import java.io.Serializable;
import java.util.*;
public class CartState implements Serializable {
    private static final long serialVersionUID=1L;
    // Session chỉ giữ ID/số lượng và màu tùy chọn, không giữ entity, giá, Serial hoặc tồn kho snapshot.
    private final Map<Long,Integer> items=new LinkedHashMap<>();
    private final Map<Long,String> colors=new LinkedHashMap<>();
    public static CartState fromSnapshot(Map<Long,Integer> items,Map<Long,String> colors){
        CartState state=new CartState();state.items.putAll(items);state.colors.putAll(colors);return state;
    }
    public synchronized Map<Long,Integer> snapshot(){return Collections.unmodifiableMap(new LinkedHashMap<>(items));}
    public synchronized Map<Long,String> colorSnapshot(){return Collections.unmodifiableMap(new LinkedHashMap<>(colors));}

    synchronized void put(Long id,int quantity){items.put(id,quantity);}
    synchronized void putColor(Long id,String color){if(color!=null&&!color.isBlank())colors.put(id,color.strip());}
    synchronized void remove(Long id){items.remove(id);colors.remove(id);}
    synchronized void clear(){items.clear();colors.clear();}
}
