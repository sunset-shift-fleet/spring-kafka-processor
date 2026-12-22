package com.zen.lab.services.program.service;

import com.zen.lab.services.program.infra.service.MetricService;
import com.zen.lab.services.program.model.Event;
import org.junit.Test;

import java.lang.reflect.Field;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.Assert.fail;

public class LiveFeedProcessorImplTest {

    private static class StubClient implements LiveFeedStoreClient {
        final List<Long> ids = new ArrayList<>();
        final List<Event> events = new ArrayList<>();

        @Override
        public Event createEvent(Long eventId, Event event) {
            ids.add(eventId);
            events.add(event);
            return event;
        }
    }

    private static class StubMetrics implements MetricService {
        final List<String> counters = new ArrayList<>();
        final List<String> histograms = new ArrayList<>();
        final List<List<String>> histogramTags = new ArrayList<>();

        @Override
        public void recordLatency(String metricName, Duration duration, String... tags) {
        }

        @Override
        public void increaseCounter(String metricName, String... tags) {
            counters.add(metricName);
        }

        @Override
        public void recordHistogram(String metricName, Duration duration, String... tags) {
            histograms.add(metricName);
            histogramTags.add(Arrays.asList(tags));
        }
    }

    private static Event eventWithFixture(Long id) throws Exception {
        Event event = Event.builder().build();
        Field f = Event.class.getDeclaredField("fixtureId");
        f.setAccessible(true);
        f.set(event, id);
        return event;
    }

    @Test
    public void successfulProcessingStoresEventAndRecordsHistogram() throws Exception {
        StubClient client = new StubClient();
        StubMetrics metrics = new StubMetrics();
        LiveFeedProcessorImpl processor = new LiveFeedProcessorImpl(client, metrics);
        Event event = eventWithFixture(42L);

        processor.process("FOOTBALL", event, 3L);

        assertThat(client.ids).containsExactly(42L);
        assertThat(client.events).containsExactly(event);
        assertThat(metrics.counters).isEmpty();
        assertThat(metrics.histograms).containsExactly("LiveFeedProcessorImpl.processed");
        assertThat(metrics.histogramTags.get(0)).containsExactly("sportType", "FOOTBALL");
    }

    @Test
    public void offsetMultipleOfEightFailsAfterStoring() throws Exception {
        StubClient client = new StubClient();
        StubMetrics metrics = new StubMetrics();
        LiveFeedProcessorImpl processor = new LiveFeedProcessorImpl(client, metrics);
        Event event = eventWithFixture(7L);

        try {
            processor.process("k", event, 8L);
            fail("expected exception");
        } catch (Exception e) {
            assertThat(e.getMessage()).startsWith(
                    "Oops, we can't process messages with offset multiple of 8 -- offset 8, message Event{");
        }
        assertThat(client.ids).containsExactly(7L);
        assertThat(metrics.counters).containsExactly("LiveFeedProcessorImpl.error");
        assertThat(metrics.histograms).isEmpty();
    }

    @Test
    public void offsetZeroAlsoFails() throws Exception {
        LiveFeedProcessorImpl processor = new LiveFeedProcessorImpl(new StubClient(), new StubMetrics());
        try {
            processor.process("k", eventWithFixture(1L), 0L);
            fail("expected exception");
        } catch (Exception e) {
            assertThat(e.getMessage()).contains("offset 0,");
        }
    }

    @Test
    public void missingFixtureIdThrowsNullPointerBeforeStoring() throws Exception {
        StubClient client = new StubClient();
        LiveFeedProcessorImpl processor = new LiveFeedProcessorImpl(client, new StubMetrics());
        try {
            processor.process("k", Event.builder().build(), 1L);
            fail("expected NullPointerException");
        } catch (NullPointerException expected) {
            assertThat(client.ids).isEmpty();
        }
    }
}
