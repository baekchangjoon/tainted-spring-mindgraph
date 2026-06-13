package com.tainted.mindgraph.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(name = "diary", url = "${services.diary.url}", primary = false)
public interface DiaryContentClient {

    @GetMapping("/internal/diaries/{id}/content")
    DiaryContent getContent(@PathVariable("id") String id);
}
