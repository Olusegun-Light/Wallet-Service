package com.olusegunlight.wallet.bank;

import com.jayway.jsonpath.JsonPath;
import com.olusegunlight.wallet.TestcontainersConfiguration;
import com.olusegunlight.wallet.bank.config.CacheConfig;
import com.olusegunlight.wallet.payment.FakePaymentProvider;
import com.olusegunlight.wallet.payment.provider.PaymentProviderUnavailableException;
import com.olusegunlight.wallet.support.TestUsers;
import com.olusegunlight.wallet.user.entity.Role;
import com.olusegunlight.wallet.user.entity.UserAccount;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.cache.CacheManager;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class BankListTest {

    @Autowired
    MockMvcTester mvc;

    @Autowired
    FakePaymentProvider provider;

    @Autowired
    CacheManager cacheManager;

    @Autowired
    StringRedisTemplate redis;

    @Autowired
    TestUsers testUsers;

    @BeforeEach
    void startWithAnEmptyCache() {
        cacheManager.getCache(CacheConfig.BANKS).clear();
    }

    @AfterEach
    void repairTheProvider() {
        provider.repair();
    }

    @Test
    void theBankListIsFetchedOnceThenServedFromTheCache() {
        String token = testUsers.newCustomerToken();
        int callsBefore = provider.bankListCalls();

        assertThat(banks(token)).hasStatusOk()
                .bodyJson()
                .hasPathSatisfying("$[0].name", name -> assertThat(name).isEqualTo("Access Bank"));
        assertThat(banks(token)).hasStatusOk();
        assertThat(banks(token)).hasStatusOk();

        assertThat(provider.bankListCalls() - callsBefore).isEqualTo(1);
    }

    @Test
    void theCachedListIsReadableJsonThatExpiresWithinADay() {
        banks(testUsers.newCustomerToken()).exchange();

        assertThat(redis.opsForValue().get("banks::NG")).contains("\"name\":\"Access Bank\"");
        assertThat(redis.getExpire("banks::NG", TimeUnit.HOURS)).isBetween(23L, 24L);
    }

    @Test
    void aProviderOutageIsNotCached() {
        String token = testUsers.newCustomerToken();
        provider.breakWith(new PaymentProviderUnavailableException("Flutterwave down"));

        assertThat(banks(token)).hasStatus(HttpStatus.SERVICE_UNAVAILABLE);

        provider.repair();
        assertThat(banks(token)).hasStatusOk();
    }

    @Test
    void theBankListNeedsALogin() {
        assertThat(mvc.get().uri("/api/v1/banks")).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void opsCanForceAFreshBankList() {
        String customerToken = testUsers.newCustomerToken();
        int callsBefore = provider.bankListCalls();
        banks(customerToken).exchange();

        assertThat(mvc.post().uri("/api/v1/admin/banks/refresh")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + testUsers.newStaffToken(Role.OPS)))
                .hasStatus(HttpStatus.NO_CONTENT);
        banks(customerToken).exchange();

        assertThat(provider.bankListCalls() - callsBefore).isEqualTo(2);
    }

    @Test
    void customersCannotRefreshTheBankList() {
        assertThat(mvc.post().uri("/api/v1/admin/banks/refresh")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + testUsers.newCustomerToken()))
                .hasStatus(HttpStatus.FORBIDDEN);
    }

    private MockMvcTester.MockMvcRequestBuilder banks(String token) {
        return mvc.get().uri("/api/v1/banks").header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
    }
}
