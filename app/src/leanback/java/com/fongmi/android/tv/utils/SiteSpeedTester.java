package com.fongmi.android.tv.utils;

import com.fongmi.android.tv.bean.Site;
import com.github.catvod.crawler.Spider;

import java.net.SocketTimeoutException;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

/** 站点测速：移植自 CatTV HomeViewModel.siteLatency。 */
public class SiteSpeedTester {

    private static final Semaphore SLOTS = new Semaphore(3);
    private static final OkHttpClient CLIENT = new OkHttpClient.Builder()
            .callTimeout(6, TimeUnit.SECONDS)
            .followRedirects(false)
            .build();

    public static String test(Site site) {
        String api = site.getApi() == null ? "" : site.getApi();
        try {
            SLOTS.acquire();
            try {
                long start = System.nanoTime();
                if (api.startsWith("http://") || api.startsWith("https://")) {
                    Request request = new Request.Builder().url(api).head().build();
                    try (Response ignored = CLIENT.newCall(request).execute()) {
                    }
                } else if (site.getType() == 3 && api.startsWith("csp_")) {
                    Spider spider = site.recent().spider();
                    String home = spider.homeContent(false);
                    if (home == null || home.trim().isEmpty()) return "无响应";
                } else {
                    return "不支持测速";
                }
                long ms = Math.max(1, (System.nanoTime() - start) / 1_000_000);
                return ms + " ms";
            } finally {
                SLOTS.release();
            }
        } catch (SocketTimeoutException e) {
            return "超时";
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return "未测通";
        } catch (Exception e) {
            return "未测通";
        }
    }
}