package com.mediaforge.backend.downloader.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class YtDlpSelectionTest {
    @Test void tiktokVideoNeverFallsBackToWatermarkedDownloadFormats() {
        var source = java.net.URI.create("https://www.tiktok.com/@owner/video/123");
        for (String branch : YtDlpProcessExecutor.buildFormatSelector("mp4", "720p", true, source).split("/")) {
            assertThat(branch).contains("[format_id!^=download]", "[format_note!*=?watermarked]");
        }
        assertThat(YtDlpProcessExecutor.buildFormatSelector("mp3", "192k", true, source)).doesNotContain("watermarked");
        assertThat(YtDlpProcessExecutor.buildFormatSelector("mp4", "720p", true, java.net.URI.create("https://youtube.com/watch?v=owned")))
                .doesNotContain("watermarked");
    }
    @Test void downloadUsesBoundedNetworkRetriesAndRejectsMissingFragments() {
        assertThat(YtDlpProcessExecutor.downloadNetworkArguments()).containsSubsequence("--socket-timeout", "30")
                .containsSubsequence("--retries", "3").containsSubsequence("--fragment-retries", "3")
                .contains("--abort-on-unavailable-fragments");
        var executor = new YtDlpProcessExecutor(new ObjectMapper(), new com.mediaforge.backend.converter.service.FFmpegProcessExecutor());
        assertThat(org.springframework.test.util.ReflectionTestUtils.getField(executor, "downloadTimeoutSeconds")).isEqualTo(3600);
    }
    @Test void youtubeArgumentsAreConfigurableAndScopedToYoutube() {
        var executor = new YtDlpProcessExecutor(new ObjectMapper(), new com.mediaforge.backend.converter.service.FFmpegProcessExecutor());
        var youtube = java.net.URI.create("https://www.youtube.com/shorts/owned");
        var tiktok = java.net.URI.create("https://www.tiktok.com/@owner/video/123");
        assertThat(executor.youtubeArguments(youtube)).isEmpty();

        org.springframework.test.util.ReflectionTestUtils.setField(executor, "potProviderHome", "/opt/bgutil/server");
        org.springframework.test.util.ReflectionTestUtils.setField(executor, "youtubePlayerClients", "default,mweb");
        assertThat(executor.youtubeArguments(youtube)).containsExactly(
                "--extractor-args", "youtubepot-bgutilscript:server_home=/opt/bgutil/server",
                "--extractor-args", "youtube:player_client=default,mweb");
        assertThat(executor.youtubeArguments(java.net.URI.create("https://youtu.be/owned"))).hasSize(4);
        assertThat(executor.youtubeArguments(tiktok)).isEmpty();

        // Values that would corrupt the yt-dlp argument are ignored rather than passed through.
        org.springframework.test.util.ReflectionTestUtils.setField(executor, "potProviderHome", "/opt/a;b");
        org.springframework.test.util.ReflectionTestUtils.setField(executor, "youtubePlayerClients", "web;rm -rf");
        assertThat(executor.youtubeArguments(youtube)).isEmpty();
        assertThat(YtDlpProcessExecutor.inspectionNetworkArguments()).containsSubsequence("--socket-timeout", "20");
    }

    @Test void youtubeDownloadsReuseInspectedMetadataOtherPlatformsReExtract(@org.junit.jupiter.api.io.TempDir java.nio.file.Path dir) throws Exception {
        var executor = new YtDlpProcessExecutor(new ObjectMapper(), new com.mediaforge.backend.converter.service.FFmpegProcessExecutor());
        var inspected = new ObjectMapper().readTree("{\"id\":\"owned\",\"formats\":[]}");
        var youtube = java.net.URI.create("https://www.youtube.com/watch?v=owned");
        assertThat(executor.downloadSourceArguments(youtube, inspected, dir))
                .containsExactly("--load-info-json", dir.resolve("source.info.json").toString());
        assertThat(new ObjectMapper().readTree(dir.resolve("source.info.json").toFile())).isEqualTo(inspected);

        var instagram = java.net.URI.create("https://instagram.com/reel/owned");
        assertThat(executor.downloadSourceArguments(instagram, inspected, dir)).containsExactly(instagram.toString());
    }

    @Test void videoSelectorsNeverFallBackToAudioOrIgnoreResolution() {
        for (String format : new String[]{"mp4", "webm"}) {
            String selector = YtDlpProcessExecutor.buildFormatSelector(format, "1080p (Full HD)", true);
            for (String branch : selector.split("/")) {
                assertThat(branch).contains("[vcodec!=none]", "[height=1080]", "[acodec!=none]");
            }
        }
        assertThat(YtDlpProcessExecutor.buildFormatSelector("webm", "720p", true)).contains("[ext=webm]");
        assertThat(YtDlpProcessExecutor.buildFormatSelector("m4a", "source", true)).doesNotContain("bestvideo");
    }

    @Test void ignoresStoryboardsAndDrmAsVideoSources() throws Exception {
        var json = new ObjectMapper().readTree("""
                {"formats":[{"ext":"mhtml","vcodec":"none","height":1080},
                {"ext":"mp4","vcodec":"h264","has_drm":true},
                {"ext":"m4a","vcodec":"none","acodec":"aac"}]}
                """);
        assertThat(YtDlpProcessExecutor.sourceHasStream(json, "vcodec")).isFalse();
        assertThat(YtDlpProcessExecutor.sourceHasStream(json, "acodec")).isTrue();
    }

    @Test void audioSourceDoesNotAdvertiseInventedVideoResolutions() throws Exception {
        var mapper = new ObjectMapper();
        var executor = new YtDlpProcessExecutor(mapper, new com.mediaforge.backend.converter.service.FFmpegProcessExecutor());
        var parser = YtDlpProcessExecutor.class.getDeclaredMethod("parseExtractorJson", String.class, java.net.URI.class);
        parser.setAccessible(true);
        String json = """
                {"ext":"m4a","formats":[{"height":27,"ext":"mhtml","vcodec":"none"},
                {"ext":"m4a","vcodec":"none","acodec":"aac"}]}
                """;
        var result = (com.mediaforge.backend.downloader.model.MediaMetadata) parser.invoke(executor, json, java.net.URI.create("https://example.com/audio"));
        assertThat(result.getMediaType()).isEqualTo("AUDIO");
        assertThat(result.getAvailableQualities()).isEmpty();
        assertThat(result.getAvailableFormats()).extracting(com.mediaforge.backend.downloader.model.MediaFormatOption::getFormat)
                .contains("m4a", "mp3").doesNotContain("mp4", "webm");
    }
}
