package com.ssafy.resolve.global.config;

import java.net.http.HttpClient;
import java.time.Duration;
import org.springframework.http.client.JdkClientHttpRequestFactory;

/** 외부 서비스 호출용 요청 팩토리. 제한 시간 없이 RestClient 를 만들지 않도록 여기서만 만든다. */
public final class ExternalHttp {

    private ExternalHttp() {
    }

    public static JdkClientHttpRequestFactory requestFactory(Duration connectTimeout, Duration readTimeout) {
        HttpClient client = HttpClient.newBuilder().connectTimeout(connectTimeout).build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(client);
        factory.setReadTimeout(readTimeout);
        return factory;
    }
}