package com.rev.lms.content.client;

import java.net.http.HttpClient;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

@Component
public class AssessmentModuleDeletionClient {
    private final RestClient client;
    public AssessmentModuleDeletionClient(@Value("${lms.content.enrollment-service-url:http://127.0.0.1:8084}") String url) {
        var factory=new JdkClientHttpRequestFactory(HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2))
                .followRedirects(HttpClient.Redirect.NEVER).build());
        factory.setReadTimeout(Duration.ofSeconds(3));
        client=RestClient.builder().baseUrl(url).requestFactory(factory).build();
    }

    public void reserve(int course,String module,String token) { change(course,module,token,true); }
    public void release(int course,String module,String token) { change(course,module,token,false); }
    private void change(int course,String module,String token,boolean reserve) {
        try {
            var request=client.method(reserve ? org.springframework.http.HttpMethod.PUT : org.springframework.http.HttpMethod.DELETE);
            request.uri("/api/v1/assessments/courses/{course}/modules/{module}/deletion",course,module)
                    .headers(h->h.setBearerAuth(token)).retrieve().toBodilessEntity();
        } catch(RestClientResponseException e) {
            int status=e.getStatusCode().value();
            if(status==409)throw new ResponseStatusException(HttpStatus.CONFLICT,"Remove all assessments first.");
            if(status==401||status==403)throw new ResponseStatusException(e.getStatusCode(),"Module deletion is not authorized.");
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Assessment Service could not verify module deletion.");
        } catch(RestClientException e) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Assessment Service could not verify module deletion.");
        }
    }
}
