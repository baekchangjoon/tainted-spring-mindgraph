package com.tainted.mindgraph.client;

/** diary-service 복호화 응답 본문. Java 11 — record 사용 금지, 평범한 클래스. */
public class DiaryContent {

    private String title;
    private String content;

    public DiaryContent() {
    }

    public DiaryContent(String title, String content) {
        this.title = title;
        this.content = content;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }
}
