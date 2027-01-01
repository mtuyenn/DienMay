package com.dienmay.storefront.service;
import com.dienmay.storefront.dto.*;
import com.dienmay.storefront.mapper.StorefrontMapper;
import com.dienmay.storefront.repository.*;
import com.dienmay.catalog.repository.*;
import com.dienmay.common.exception.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.*;
import java.math.BigDecimal;
import java.util.*;
@Service @Transactional(readOnly=true)
public class StorefrontService {
    private final PublicProductRepository products;private final PublicStockRepository stock;private final CategoryRepository categories;private final BrandRepository brands;private final StorefrontMapper mapper;private final org.springframework.beans.factory.ObjectProvider<ProductImageRepository> productImages;
    public StorefrontService(PublicProductRepository products,PublicStockRepository stock,CategoryRepository categories,BrandRepository brands,StorefrontMapper mapper){this(products,stock,categories,brands,mapper,null);}
    @org.springframework.beans.factory.annotation.Autowired
    public StorefrontService(PublicProductRepository products,PublicStockRepository stock,CategoryRepository categories,BrandRepository brands,StorefrontMapper mapper,org.springframework.beans.factory.ObjectProvider<ProductImageRepository> productImages){this.products=products;this.stock=stock;this.categories=categories;this.brands=brands;this.mapper=mapper;this.productImages=productImages;}
    public Page<ProductCard> search(String keyword,Long category,Long brand,BigDecimal min,BigDecimal max,String sort,int page){
        if((min!=null&&(min.signum()<0||min.stripTrailingZeros().scale()>0))||(max!=null&&(max.signum()<0||max.stripTrailingZeros().scale()>0)))throw new BusinessException("Giá lọc phải là số nguyên đồng không âm.");
        if(min!=null&&max!=null&&min.compareTo(max)>0)throw new BusinessException("Giá từ không được lớn hơn giá đến.");
        Sort order=switch(sort==null?"":sort){case "priceAsc"->Sort.by("price").ascending().and(Sort.by("id"));case "priceDesc"->Sort.by("price").descending().and(Sort.by("id"));default->Sort.by(Sort.Direction.DESC,"createdAt").and(Sort.by(Sort.Direction.ASC,"id"));};
        String pattern=com.dienmay.common.pagination.SearchTerms.contains(keyword,true);
        return products.search(pattern,category,brand,min,max,com.dienmay.common.pagination.PageRequestFactory.of(Math.max(page,0),12,order)).map(mapper::card);
    }
    public ProductDetail detail(Long id){
        var p=products.findActive(id).orElseThrow(()->new ResourceNotFoundException("Không tìm thấy sản phẩm."));
        LinkedHashSet<String> gallery=new LinkedHashSet<>();
        if(p.getImageUrl()!=null&&!p.getImageUrl().isBlank())gallery.add(p.getImageUrl());
        ProductImageRepository imgRepo=productImages==null?null:productImages.getIfAvailable();
        if(imgRepo!=null){
            var extras=imgRepo.findByProductIdOrderBySortOrderAscIdAsc(id);
            if(extras!=null)extras.forEach(img->{if(img.getImageUrl()!=null&&!img.getImageUrl().isBlank())gallery.add(img.getImageUrl());});
        }
        List<ProductDetail.SpecGroup> specGroups=parseSpecs(p.getSpecifications());
        List<ProductDetail.HighlightItem> highlights=new ArrayList<>();
        StringBuilder body=new StringBuilder();
        if(p.getDescription()!=null){
            for(String rawLine:p.getDescription().split("\\R")){
                String line=rawLine.trim();
                if(line.startsWith("•")||line.startsWith("- ")){
                    String content=line.replaceFirst("^[•\\-]\\s*","");
                    int colon=content.indexOf(':');
                    if(colon>0&&colon<60){
                        highlights.add(new ProductDetail.HighlightItem(content.substring(0,colon).trim(),content.substring(colon+1).trim()));
                    }else if(!content.isEmpty()){
                        highlights.add(new ProductDetail.HighlightItem(null,content));
                    }
                }else{
                    if(body.length()>0||!line.isEmpty()){
                        if(body.length()>0)body.append('\n');
                        body.append(rawLine);
                    }
                }
            }
        }
        String article=body.toString().trim();
        return new ProductDetail(mapper.card(p),p.getDescription(),p.getWarrantyMonths(),
                stock.findForProducts(List.of(id)),List.copyOf(gallery),specGroups,
                List.copyOf(highlights),article.isEmpty()?p.getDescription():article);
    }

    private static List<ProductDetail.SpecGroup> parseSpecs(String raw){
        if(raw==null||raw.isBlank())return List.of();
        List<ProductDetail.SpecGroup> groups=new ArrayList<>();
        String currentTitle="Tổng quan";
        List<ProductDetail.SpecRow> currentRows=new ArrayList<>();
        for(String rawLine:raw.split("\\R")){
            String line=rawLine.trim();
            if(line.isEmpty())continue;
            if(line.startsWith("[")&&line.endsWith("]")&&line.length()>2){
                if(!currentRows.isEmpty()){
                    groups.add(new ProductDetail.SpecGroup(currentTitle,List.copyOf(currentRows)));
                    currentRows=new ArrayList<>();
                }
                currentTitle=line.substring(1,line.length()-1).trim();
            }else{
                int colon=line.indexOf(':');
                if(colon>0){
                    String k=line.substring(0,colon).trim();
                    String v=line.substring(colon+1).trim();
                    if(!k.isEmpty()&&!v.isEmpty())currentRows.add(new ProductDetail.SpecRow(k,v));
                }
            }
        }
        if(!currentRows.isEmpty())groups.add(new ProductDetail.SpecGroup(currentTitle,List.copyOf(currentRows)));
        return List.copyOf(groups);
    }
    public List<ProductCard> relatedProducts(Long id,int limit){
        if(id==null||limit<=0)return List.of();
        var rows=products.findRelated(id,PageRequest.of(0,Math.min(limit,12),Sort.by(Sort.Direction.DESC,"createdAt").and(Sort.by("id"))));
        return rows==null?List.of():rows.stream().map(mapper::card).toList();
    }
    public Map<Long,ProductCard> cardsByIds(Collection<Long> ids){
        if(ids==null||ids.isEmpty())return Map.of();
        Map<Long,ProductCard> map=new LinkedHashMap<>();
        for(var p:products.findForCart(ids)){
            if(p.getStatus()==com.dienmay.catalog.entity.ProductStatus.ACTIVE){
                map.put(p.getId(),mapper.card(p));
            }
        }
        return map;
    }
    private static final List<String> CATEGORY_ORDER = List.of(
        "tivi", "tủ lạnh", "máy giặt", "máy lạnh", "điều hòa",
        "bếp điện âm", "bếp điện", "nồi cơm điện", "máy hút bụi",
        "loa", "điện thoại", "laptop", "phụ kiện",
        "máy nước nóng", "máy sấy quần áo"
    );

    private static int categoryRank(String name) {
        if (name == null) return 999;
        String lower = name.trim().toLowerCase(Locale.ROOT);
        int idx = CATEGORY_ORDER.indexOf(lower);
        return idx >= 0 ? idx : 500;
    }

    public List<ProductCard> homeProducts() {
        var all = products.findAllActiveForShowcase();
        if (all == null || all.isEmpty()) return List.of();
        Map<String, List<com.dienmay.catalog.entity.Product>> byCat = new LinkedHashMap<>();
        all.stream()
            .sorted(Comparator.comparingInt((com.dienmay.catalog.entity.Product p) -> categoryRank(p.getCategory().getName()))
                .thenComparing(com.dienmay.catalog.entity.Product::getId))
            .forEach(p -> byCat.computeIfAbsent(p.getCategory().getName(), k -> new ArrayList<>()).add(p));
        List<ProductCard> interleaved = new ArrayList<>(all.size());
        boolean added = true;
        int round = 0;
        while (added && interleaved.size() < 80) {
            added = false;
            for (var bucket : byCat.values()) {
                if (round < bucket.size()) {
                    interleaved.add(mapper.card(bucket.get(round)));
                    added = true;
                }
            }
            round++;
        }
        return interleaved;
    }

    public List<CatalogChoice> categories(){
        Map<Long,BigDecimal> mins=new HashMap<>();
        List<Object[]> rows=products.minPriceByCategory();
        if(rows!=null){for(Object[] r:rows){if(r!=null&&r.length>=2&&r[0] instanceof Long cid&&r[1] instanceof BigDecimal price)mins.put(cid,price);}}
        return categories.findAll(Sort.by("name")).stream()
            .sorted(Comparator.comparingInt((com.dienmay.catalog.entity.Category c) -> categoryRank(c.getName()))
                .thenComparing(com.dienmay.catalog.entity.Category::getName, String.CASE_INSENSITIVE_ORDER))
            .map(c->new CatalogChoice(c.getId(),c.getName(),c.getImageUrl(),mins.get(c.getId())))
            .toList();
    }
    public List<CatalogChoice> brands(){return brands.findAll(Sort.by("name")).stream().map(b->new CatalogChoice(b.getId(),b.getName())).toList();}
}
