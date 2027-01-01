package com.dienmay.storefront.web;
import com.dienmay.marketing.dto.ActiveDealView;
import com.dienmay.marketing.dto.HeroBannerView;
import com.dienmay.marketing.entity.CampaignPlacement;
import com.dienmay.marketing.service.HeroBannerService;
import com.dienmay.marketing.service.PromotionCampaignService;
import com.dienmay.sales.service.InstallmentService;
import com.dienmay.storefront.dto.BlogPostView;
import com.dienmay.storefront.dto.CompareItemView;
import com.dienmay.storefront.dto.CompareSpecRow;
import com.dienmay.storefront.dto.ProductCard;
import com.dienmay.storefront.dto.ProductDetail;
import com.dienmay.storefront.service.MarketingBlogService;
import com.dienmay.storefront.service.StorefrontService;
import com.dienmay.common.exception.BusinessException;
import com.dienmay.common.exception.ResourceNotFoundException;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import java.math.BigDecimal;
import java.util.*;

@Controller public class StorefrontController {
    private final StorefrontService service;
    private final ObjectProvider<com.dienmay.storefront.service.ProductVariantResolver> variantResolver;
    private final ObjectProvider<PromotionCampaignService> campaignService;
    private final ObjectProvider<HeroBannerService> bannerService;
    private final ObjectProvider<InstallmentService> installmentService;
    private final ObjectProvider<MarketingBlogService> blogService;

    public StorefrontController(StorefrontService service){this(service,null,null,null,null,null);}
    public StorefrontController(StorefrontService service,ObjectProvider<com.dienmay.storefront.service.ProductVariantResolver> variantResolver){this(service,variantResolver,null,null,null,null);}
    public StorefrontController(StorefrontService service,
                                ObjectProvider<com.dienmay.storefront.service.ProductVariantResolver> variantResolver,
                                ObjectProvider<PromotionCampaignService> campaignService,
                                ObjectProvider<HeroBannerService> bannerService){
        this(service,variantResolver,campaignService,bannerService,null,null);
    }
    @Autowired
    public StorefrontController(StorefrontService service,
                                ObjectProvider<com.dienmay.storefront.service.ProductVariantResolver> variantResolver,
                                ObjectProvider<PromotionCampaignService> campaignService,
                                ObjectProvider<HeroBannerService> bannerService,
                                ObjectProvider<InstallmentService> installmentService,
                                ObjectProvider<MarketingBlogService> blogService){
        this.service=service;this.variantResolver=variantResolver;this.campaignService=campaignService;
        this.bannerService=bannerService;this.installmentService=installmentService;this.blogService=blogService;
    }

    @GetMapping("/") public String home(Model model){
        model.addAttribute("categories",service.categories());
        var showcase=service.homeProducts();
        if(showcase==null||showcase.isEmpty()){showcase=service.search(null,null,null,null,null,"newest",0).getContent();}
        model.addAttribute("products",showcase);
        model.addAttribute("storeHome", true);
        // Use a product thumbnail when the category has no artwork of its own.
        Map<String, String> categoryPhotos = new LinkedHashMap<>();
        for (ProductCard product : showcase) {
            if (product.imageUrl() != null && !product.imageUrl().isBlank()) {
                categoryPhotos.putIfAbsent(product.categoryName(), product.imageUrl());
            }
        }
        model.addAttribute("categoryPhotos", categoryPhotos);

        PromotionCampaignService promo=campaignService==null?null:campaignService.getIfAvailable();
        Map<Long,ActiveDealView> flashMap=new LinkedHashMap<>();
        Map<Long,ActiveDealView> hotMap=new LinkedHashMap<>();
        List<ProductCard> flashCards=showcase;
        List<ProductCard> hotCards=showcase;
        List<ActiveDealView> upcomingDeals=List.of();
        Map<Long,ProductCard> upcomingCards=Map.of();
        ActiveDealView spotlightDeal=null;
        ProductCard spotlightCard=null;
        if(promo!=null){
            var liveFlash=promo.activeDealsByPlacement(CampaignPlacement.FLASH_SALE);
            var liveHot=promo.activeDealsByPlacement(CampaignPlacement.HOT_DEAL);
            upcomingDeals=promo.upcomingDeals();
            Set<Long> promoIds=new LinkedHashSet<>();
            liveFlash.forEach(d->{flashMap.put(d.productId(),d);promoIds.add(d.productId());});
            liveHot.forEach(d->{hotMap.put(d.productId(),d);promoIds.add(d.productId());});
            upcomingDeals.forEach(d->promoIds.add(d.productId()));
            Map<Long,ProductCard> extra=promoIds.isEmpty()?Map.of():service.cardsByIds(promoIds);
            upcomingCards=extra;
            if(!liveFlash.isEmpty()){
                flashCards=mergePinned(liveFlash,extra,showcase);
                spotlightDeal=liveFlash.get(0);
                spotlightCard=extra.get(spotlightDeal.productId());
            } else if(!liveHot.isEmpty()){
                spotlightDeal=liveHot.get(0);
                spotlightCard=extra.get(spotlightDeal.productId());
            }
            if(!liveHot.isEmpty()) hotCards=mergePinned(liveHot,extra,showcase);
        }
        HeroBannerService bannerSvc=bannerService==null?null:bannerService.getIfAvailable();
        List<HeroBannerView> heroBanners=bannerSvc==null?List.of():bannerSvc.activeBanners();
        model.addAttribute("heroBanners",heroBanners);
        model.addAttribute("flashSaleProducts",flashCards);
        model.addAttribute("hotDealProducts",hotCards);
        model.addAttribute("activeFlashMap",flashMap);
        model.addAttribute("activeHotMap",hotMap);
        model.addAttribute("upcomingDeals",upcomingDeals);
        model.addAttribute("upcomingCards",upcomingCards);
        model.addAttribute("spotlightDeal",spotlightDeal);
        model.addAttribute("spotlightCard",spotlightCard);
        MarketingBlogService blogs = blogService == null ? null : blogService.getIfAvailable();
        model.addAttribute("blogPosts", blogs == null ? List.of() : blogs.featuredPosts());
        return "storefront/home";
    }

    @GetMapping("/tin-tuc")
    public String blogList(Model model) {
        MarketingBlogService blogs = blogService == null ? null : blogService.getIfAvailable();
        List<BlogPostView> posts = blogs == null ? List.of() : blogs.allPosts();
        model.addAttribute("posts", posts);
        return "storefront/blog/list";
    }

    @GetMapping("/tin-tuc/{slug}")
    public String blogDetail(@PathVariable String slug, Model model) {
        MarketingBlogService blogs = blogService == null ? null : blogService.getIfAvailable();
        BlogPostView post = (blogs == null ? Optional.<BlogPostView>empty() : blogs.findBySlug(slug))
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy bài viết khuyến mãi."));
        model.addAttribute("post", post);
        model.addAttribute("relatedPosts", blogs.relatedPosts(post.slug()));
        return "storefront/blog/detail";
    }

    private List<ProductCard> mergePinned(List<ActiveDealView> liveDeals, Map<Long,ProductCard> extraCards, List<ProductCard> fallback){
        List<ProductCard> merged=new ArrayList<>();
        Set<Long> seen=new LinkedHashSet<>();
        for(ActiveDealView deal:liveDeals){
            ProductCard card=extraCards.get(deal.productId());
            if(card!=null&&seen.add(card.id())) merged.add(card);
        }
        if(fallback!=null){
            for(ProductCard card:fallback){
                if(seen.add(card.id())) merged.add(card);
            }
        }
        return merged;
    }

    @GetMapping({"/products","/search"}) public String products(@RequestParam(required=false) String keyword,@RequestParam(required=false) Long categoryId,@RequestParam(required=false) Long brandId,@RequestParam(required=false) BigDecimal minPrice,@RequestParam(required=false) BigDecimal maxPrice,@RequestParam(defaultValue="newest") String sort,@RequestParam(defaultValue="0") int page,Model model){
        org.springframework.data.domain.Page<ProductCard> result;
        try{result=service.search(keyword,categoryId,brandId,minPrice,maxPrice,sort,page);}catch(BusinessException error){model.addAttribute("error",error.getMessage());result=org.springframework.data.domain.Page.empty();}
        model.addAttribute("page",result);
        PromotionCampaignService promo=campaignService==null?null:campaignService.getIfAvailable();
        Map<Long,ActiveDealView> dealMap=Map.of();
        if(promo!=null&&result!=null&&!result.isEmpty()){
            dealMap=promo.activeDealsMap(result.getContent().stream().map(ProductCard::id).toList());
        }
        model.addAttribute("activeDealMap",dealMap);
        model.addAttribute("categories",service.categories());model.addAttribute("brands",service.brands());model.addAttribute("keyword",keyword);model.addAttribute("categoryId",categoryId);model.addAttribute("brandId",brandId);model.addAttribute("minPrice",minPrice);model.addAttribute("maxPrice",maxPrice);model.addAttribute("sort",sort);return "storefront/products";
    }

    @GetMapping("/products/{id}") public String detail(@PathVariable Long id,Model model){
        var detail=service.detail(id);
        model.addAttribute("detail",detail);
        PromotionCampaignService promo=campaignService==null?null:campaignService.getIfAvailable();
        model.addAttribute("activeDeal",promo==null?null:promo.activeDealForProduct(id).orElse(null));
        var resolver=variantResolver==null?null:variantResolver.getIfAvailable();
        if(resolver!=null){
            model.addAttribute("variants",resolver.siblingVariants(id));
            model.addAttribute("colors",resolver.colorsFor(detail.product().categoryName(),detail.product().name()));
        }else{
            model.addAttribute("variants",List.of());
            model.addAttribute("colors",List.of());
        }
        List<ProductCard> related;
        try{related=service.relatedProducts(id,5);}catch(RuntimeException error){related=null;}
        model.addAttribute("relatedProducts",related==null?List.of():related);
        return "storefront/product";
    }

    /** So sánh tối đa 4 sản phẩm kiểu Best Buy: đồng bộ giá ưu đãi, bảo hành, tồn kho, trả góp 0% và thông số kỹ thuật. */
    @GetMapping("/products/compare")
    public String compare(@RequestParam(required = false) String ids, Model model) {
        List<Long> parsedIds = new ArrayList<>();
        if (ids != null && !ids.isBlank()) {
            for (String raw : ids.split(",")) {
                if (parsedIds.size() >= 4) break;
                try {
                    long id = Long.parseLong(raw.trim());
                    if (id > 0 && !parsedIds.contains(id)) parsedIds.add(id);
                } catch (NumberFormatException ignored) {
                    // ignore invalid id
                }
            }
        }
        PromotionCampaignService promo = campaignService == null ? null : campaignService.getIfAvailable();
        InstallmentService instSvc = installmentService == null ? null : installmentService.getIfAvailable();

        List<ProductDetail> details = new ArrayList<>();
        List<CompareItemView> items = new ArrayList<>();
        for (Long id : parsedIds) {
            try {
                ProductDetail d = service.detail(id);
                if (d == null || d.product() == null) continue;
                ProductCard p = d.product();
                ActiveDealView deal = promo == null ? null : promo.activeDealForProduct(id).orElse(null);
                BigDecimal effPrice = deal != null ? deal.salePrice() : p.price();
                BigDecimal minMonthly = null;
                if (instSvc != null && effPrice != null) {
                    var sims = instSvc.simulate(effPrice);
                    minMonthly = sims.stream().map(s -> s.monthlyAmount()).min(BigDecimal::compareTo).orElse(null);
                }
                int inStock = d.availability() == null ? 0 : (int) d.availability().stream().filter(a -> a.available() > 0).count();
                int totalBranches = d.availability() == null ? 0 : d.availability().size();
                details.add(d);
                items.add(new CompareItemView(
                        p.id(), p.name(), p.brandName(), p.categoryName(), p.imageUrl(),
                        p.price(), effPrice, deal != null ? deal.discountPercent() : null,
                        d.warrantyMonths(), inStock, totalBranches, minMonthly));
            } catch (RuntimeException ignored) {
                // skip unavailable/deleted product
            }
        }

        // Xây dựng ma trận thông số kỹ thuật thống nhất giữa các sản phẩm
        Map<String, String> keyToGroup = new LinkedHashMap<>();
        Map<String, String> keyToLabel = new LinkedHashMap<>();
        List<Map<String, String>> perProductSpecs = new ArrayList<>();
        for (ProductDetail d : details) {
            Map<String, String> map = new LinkedHashMap<>();
            if (d.specGroups() != null) {
                for (var g : d.specGroups()) {
                    if (g.rows() == null) continue;
                    for (var r : g.rows()) {
                        String normKey = (g.title() + "::" + r.label()).toLowerCase(Locale.ROOT).trim();
                        keyToGroup.putIfAbsent(normKey, g.title());
                        keyToLabel.putIfAbsent(normKey, r.label());
                        map.put(normKey, r.value() == null || r.value().isBlank() ? "—" : r.value().trim());
                    }
                }
            }
            perProductSpecs.add(map);
        }
        List<CompareSpecRow> specRows = new ArrayList<>();
        for (String k : keyToLabel.keySet()) {
            List<String> vals = new ArrayList<>();
            Set<String> distinct = new HashSet<>();
            for (Map<String, String> m : perProductSpecs) {
                String v = m.getOrDefault(k, "—");
                vals.add(v);
                distinct.add(v.toLowerCase(Locale.ROOT));
            }
            specRows.add(new CompareSpecRow(keyToGroup.get(k), keyToLabel.get(k), vals, distinct.size() > 1));
        }

        BigDecimal lowestPrice = items.stream().map(CompareItemView::effectivePrice).filter(Objects::nonNull)
                .min(BigDecimal::compareTo).orElse(null);
        Integer maxWarranty = items.stream().map(CompareItemView::warrantyMonths).max(Integer::compareTo).orElse(null);
        boolean brandDiff = items.stream().map(CompareItemView::brandName).filter(Objects::nonNull).distinct().count() > 1;
        boolean categoryDiff = items.stream().map(CompareItemView::categoryName).filter(Objects::nonNull).distinct().count() > 1;
        boolean warrantyDiff = items.stream().map(CompareItemView::warrantyMonths).distinct().count() > 1;

        model.addAttribute("compareItems", items);
        model.addAttribute("specRows", specRows);
        model.addAttribute("lowestPrice", lowestPrice);
        model.addAttribute("maxWarranty", maxWarranty);
        model.addAttribute("brandDiff", brandDiff);
        model.addAttribute("categoryDiff", categoryDiff);
        model.addAttribute("warrantyDiff", warrantyDiff);
        return "storefront/compare";
    }
}
