package com.yeoksamunni.member;

import com.yeoksamunni.auth.dto.EmailPurpose;
import com.yeoksamunni.support.ApiTest;
import com.yeoksamunni.support.Browser;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class MemberPhoneApiTest extends ApiTest {

    private static final String PHONE = "/api/members/me/phone";

    @Test
    void 개인정보_수집에_동의해야_가입되고_동의한_시각이_남는다() {
        Browser browser = browser();
        String email = newEmail();
        verifyEmail(browser, email, EmailPurpose.SIGNUP);

        Map<String, Object> form = new HashMap<>(signupForm());
        form.put("privacyAgreed", false);
        assertThat(browser.post("/api/members/signup", form).code()).isEqualTo("INVALID_INPUT");
        form.remove("privacyAgreed");
        assertThat(browser.post("/api/members/signup", form).code()).isEqualTo("INVALID_INPUT");
        assertThat(count("SELECT COUNT(*) FROM member")).isZero();

        assertThat(browser.post("/api/members/signup", signupForm()).status()).isEqualTo(201);
        assertThat(count("SELECT COUNT(*) FROM member WHERE privacy_agreed_at IS NOT NULL")).isEqualTo(1);
    }

    @Test
    void 내_전화번호만_보고_바꾼다() {
        Browser me = browser();
        Browser other = browser();
        signup(me, newEmail());
        signup(other, newEmail());
        assertThat(me.get(PHONE).body().path("phone").asString()).isEqualTo("01012345678");

        Browser.Result changed = me.send("PUT", PHONE, Map.of("phone", "010-9876-5432"));
        assertThat(changed.status()).isEqualTo(200);
        assertThat(changed.body().path("phone").asString()).isEqualTo("01098765432");
        assertThat(me.send("PUT", PHONE, Map.of("phone", "01098765432")).status()).isEqualTo(200); // 같은 번호

        assertThat(me.send("PUT", PHONE, Map.of("phone", "02-123-4567")).code()).isEqualTo("INVALID_INPUT");
        assertThat(me.get(PHONE).body().path("phone").asString()).isEqualTo("01098765432");
        assertThat(other.get(PHONE).body().path("phone").asString()).isEqualTo("01012345678");
    }

    @Test
    void 로그인하지_않았거나_게스트면_쓸_수_없다() {
        assertThat(browser().get(PHONE).status()).isEqualTo(401);

        Browser guest = browser();
        guest.post("/api/members/guest", null);
        assertThat(guest.get(PHONE).code()).isEqualTo("MEMBER_ONLY");
        assertThat(guest.send("PUT", PHONE, Map.of("phone", "01098765432")).code()).isEqualTo("MEMBER_ONLY");
        assertThat(count("SELECT COUNT(*) FROM member WHERE phone IS NOT NULL")).isZero();
    }

    @Test
    void 게스트가_가입할_때도_동의한_시각이_남는다() {
        Browser guest = browser();
        guest.post("/api/members/guest", null);
        assertThat(signup(guest, newEmail()).status()).isEqualTo(201);
        assertThat(count("SELECT COUNT(*) FROM member WHERE is_guest = 0 AND privacy_agreed_at IS NOT NULL")).isEqualTo(1);
        assertThat(guest.get(PHONE).body().path("phone").asString()).isEqualTo("01012345678");
    }
}
