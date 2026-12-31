package in.maitraautomobiles.store.config;

import in.maitraautomobiles.store.common.AppProperties;
import in.maitraautomobiles.store.auth.AdminAccess;
import in.maitraautomobiles.store.auth.GoogleLoginHandler;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.oauth2.client.CommonOAuth2Provider;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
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

    /** Sets who may use which address, and the protections of every page. */
    @Bean
    SecurityFilterChain security(HttpSecurity http, GoogleLoginHandler googleLogin, AdminAccess adminAccess,
                                 ObjectProvider<ClientRegistrationRepository> google) throws Exception {
        http.authorizeHttpRequests(a -> a
                        .requestMatchers("/api/admin/**").access(adminAccess)
                        .requestMatchers("/api/account/**", "/api/cart/**", "/api/bookings/**").authenticated()
                        .anyRequest().permitAll())
                // Razorpay signs its calls, so they do not need the browser's CSRF token.
                .csrf(c -> c.spa().ignoringRequestMatchers("/api/webhooks/**"))
                .exceptionHandling(e -> e.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                .headers(h -> h.contentSecurityPolicy(p -> p.policyDirectives(CSP)))
                .logout(l -> l.logoutUrl("/api/auth/logout")
                        .logoutSuccessHandler(new HttpStatusReturningLogoutSuccessHandler(HttpStatus.NO_CONTENT)));

        if (google.getIfAvailable() != null) {
            http.oauth2Login(o -> o.successHandler(googleLogin)
                    .failureHandler((request, response, e) -> response.sendRedirect(GoogleLoginHandler.FAILED)));
        }
        return http.build();
    }

    /** Connects Google login. It is left out when its two keys are missing. */
    @Bean
    @ConditionalOnExpression("!'${app.google.client-id:}'.isBlank() and !'${app.google.client-secret:}'.isBlank()")
    ClientRegistrationRepository googleSignIn(AppProperties props) {
        return new InMemoryClientRegistrationRepository(CommonOAuth2Provider.GOOGLE.getBuilder("google")
                .clientId(props.google().clientId()).clientSecret(props.google().clientSecret()).build());
    }

    /** Chooses BCrypt, a slow hash, for storing passwords. */
    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /** Stops Spring from creating a default user. The auth package checks passwords itself. */
    @Bean
    UserDetailsService noDefaultUser() {
        return name -> {
            throw new UsernameNotFoundException("Not used");
        };
    }
}
