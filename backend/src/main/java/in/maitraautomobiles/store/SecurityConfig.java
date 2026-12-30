package in.maitraautomobiles.store;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.oauth2.client.CommonOAuth2Provider;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.logout.HttpStatusReturningLogoutSuccessHandler;

@Configuration
class SecurityConfig {
    private static final String CSP = String.join("; ",
            "default-src 'self'",
            "script-src 'self' https://*.razorpay.com",
            "frame-src https://*.razorpay.com",
            "connect-src 'self' https://*.razorpay.com",
            "img-src 'self' data: blob: https://*.razorpay.com",
            "style-src 'self' 'unsafe-inline'",
            "object-src 'none'", "base-uri 'self'", "frame-ancestors 'none'");

    @Bean
    SecurityFilterChain security(HttpSecurity http, LoginService login,
                                 ObjectProvider<ClientRegistrationRepository> google) throws Exception {
        http.authorizeHttpRequests(a -> a
                        .requestMatchers("/api/admin/**").hasRole("ADMIN")
                        .requestMatchers("/api/cart/**", "/api/bookings/**").authenticated()
                        .anyRequest().permitAll())
                // Razorpay signs its calls, so they do not need the browser's CSRF token.
                .csrf(c -> c.spa().ignoringRequestMatchers("/api/webhooks/**"))
                .exceptionHandling(e -> e.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                .headers(h -> h.contentSecurityPolicy(p -> p.policyDirectives(CSP)))
                .logout(l -> l.logoutUrl("/api/auth/logout")
                        .logoutSuccessHandler(new HttpStatusReturningLogoutSuccessHandler(HttpStatus.NO_CONTENT)));

        if (google.getIfAvailable() != null) {
            http.oauth2Login(o -> o
                    .successHandler((request, response, auth) -> {
                        OidcUser person = (OidcUser) auth.getPrincipal();
                        if (!Boolean.TRUE.equals(person.getEmailVerified())) {
                            request.getSession().invalidate();
                            response.sendRedirect("/login?error=google");
                            return;
                        }
                        login.openSession(login.upsertUser(person.getEmail(), person.getFullName()), request, response);
                        response.sendRedirect("/login/done");
                    })
                    .failureHandler((request, response, e) -> response.sendRedirect("/login?error=google")));
        }
        return http.build();
    }

    @Bean
    @ConditionalOnExpression("!'${app.google.client-id:}'.isBlank() and !'${app.google.client-secret:}'.isBlank()")
    ClientRegistrationRepository googleSignIn(AppProperties props) {
        return new InMemoryClientRegistrationRepository(CommonOAuth2Provider.GOOGLE.getBuilder("google")
                .clientId(props.google().clientId()).clientSecret(props.google().clientSecret()).build());
    }

    /** There are no passwords. This also stops Spring from creating a default user. */
    @Bean
    UserDetailsService noPasswordLogins() {
        return name -> {
            throw new UsernameNotFoundException("Password login is not used");
        };
    }
}
