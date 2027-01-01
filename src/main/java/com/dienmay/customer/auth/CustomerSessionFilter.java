package com.dienmay.customer.auth;

import com.dienmay.customer.repository.CustomerRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.security.web.util.matcher.*;
import org.springframework.web.filter.OncePerRequestFilter;
import java.io.IOException;

/** Chỉ đăng ký trong customerChain; thu hồi riêng realm khách, giữ session và giỏ. */
public final class CustomerSessionFilter extends OncePerRequestFilter {
    public static final RequestMatcher PROTECTED = new OrRequestMatcher(
            new AntPathRequestMatcher("/order-lookup"),new AntPathRequestMatcher("/order-lookup/**"),
            new AntPathRequestMatcher("/account"),new AntPathRequestMatcher("/account/**"),
            new AntPathRequestMatcher("/checkout"),new AntPathRequestMatcher("/checkout/**"),
            new AntPathRequestMatcher("/orders"),new AntPathRequestMatcher("/orders/**"));
    private final ObjectProvider<CustomerRepository> customers;
    private final SecurityContextRepository contexts;
    private final CsrfTokenRepository tokens;
    public CustomerSessionFilter(ObjectProvider<CustomerRepository> customers,SecurityContextRepository contexts,CsrfTokenRepository tokens){
        this.customers=customers;this.contexts=contexts;this.tokens=tokens;
    }
    @Override protected void doFilterInternal(HttpServletRequest request,HttpServletResponse response,FilterChain chain)throws ServletException,IOException{
        var auth=SecurityContextHolder.getContext().getAuthentication();
        if(auth!=null&&auth.getPrincipal() instanceof CustomerUserDetails customer
                &&(customer.getCustomerId()==null||customers.getObject().findActivePasswordHash(customer.getCustomerId()).filter(customer::matchesPasswordHash).isEmpty())){
            contexts.saveContext(SecurityContextHolder.createEmptyContext(),request,response);
            tokens.saveToken(null,request,response);
            var session=request.getSession(false);
            if(session!=null){
                session.removeAttribute("CUSTOMER_SAVED_REQUEST");
                session.removeAttribute("CHECKOUT_DRAFTS");
            }
            SecurityContextHolder.clearContext();
            if(PROTECTED.matches(request)){response.sendError(HttpServletResponse.SC_FORBIDDEN);return;}
            // CsrfFilter đã gắn deferred token cũ trước khi realm bị thu hồi. Public form
            // phải render token mới, nếu không POST tiếp theo sẽ dùng token đã bị xóa.
            new org.springframework.security.web.csrf.XorCsrfTokenRequestAttributeHandler().handle(
                    request,response,tokens.loadDeferredToken(request,response)::get);
            // Public storefront vẫn dùng được sau thu hồi, không trả lỗi cho khách vãng lai.
        }
        chain.doFilter(request,response);
    }
}
