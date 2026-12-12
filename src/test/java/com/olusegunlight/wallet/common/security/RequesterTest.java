package com.olusegunlight.wallet.common.security;

import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;

import static org.assertj.core.api.Assertions.assertThat;

class RequesterTest {

    @Test
    void aCustomerIsNotStaff() {
        Requester requester = Requester.from(UsernamePasswordAuthenticationToken.authenticated(
                "ada@example.com", null, AuthorityUtils.createAuthorityList("ROLE_CUSTOMER")));

        assertThat(requester.email()).isEqualTo("ada@example.com");
        assertThat(requester.staff()).isFalse();
    }

    @Test
    void opsAndAdminAreStaff() {
        Requester ops = Requester.from(UsernamePasswordAuthenticationToken.authenticated(
                "sade@example.com", null, AuthorityUtils.createAuthorityList("ROLE_OPS")));
        Requester admin = Requester.from(UsernamePasswordAuthenticationToken.authenticated(
                "ops@wallet.local", null, AuthorityUtils.createAuthorityList("ROLE_ADMIN")));

        assertThat(ops.staff()).isTrue();
        assertThat(admin.staff()).isTrue();
    }
}
