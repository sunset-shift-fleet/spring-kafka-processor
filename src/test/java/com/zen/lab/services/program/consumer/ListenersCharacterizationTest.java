package com.zen.lab.services.program.consumer;

import com.zen.lab.services.program.model.Event;
import com.zen.lab.services.program.service.LiveFeedProcessor;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

public class ListenersCharacterizationTest {

    private static class RecordingProcessor implements LiveFeedProcessor {
        final List<String> keys = new ArrayList<>();
        final List<Event> events = new ArrayList<>();
        final List<Long> offsets = new ArrayList<>();
        final boolean failing;

        RecordingProcessor(boolean failing) {
            this.failing = failing;
        }

        @Override
        public void process(String key, Event message, long offset) throws Exception {
            keys.add(key);
            events.add(message);
            offsets.add(offset);
            if (failing) {
                throw new Exception("boom");
            }
        }
    }

    private static ConsumerRecord<String, Event> record(long offset, String key, Event event) {
        return new ConsumerRecord<>("live-sports-feed", 0, offset, key, event);
    }

    @Test
    public void messageListenerDelegates() {
        RecordingProcessor p = new RecordingProcessor(false);
        Event e = Event.builder().build();
        new LiveFeedMessageListener(p).onMessage(record(5L, "k", e));
        assertThat(p.keys).containsExactly("k");
        assertThat(p.events).containsExactly(e);
        assertThat(p.offsets).containsExactly(5L);
    }

    @Test
    public void messageListenerSwallowsProcessorException() {
        RecordingProcessor p = new RecordingProcessor(true);
        new LiveFeedMessageListener(p).onMessage(record(6L, "k", Event.builder().build()));
        assertThat(p.offsets).containsExactly(6L);
    }

    @Test
    public void batchListenerProcessesEveryRecordEvenWhenFailing() {
        RecordingProcessor p = new RecordingProcessor(true);
        Event e1 = Event.builder().build();
        Event e2 = Event.builder().build();
        new LiveFeedBatchListener(p).onMessage(
                Arrays.asList(record(1L, "a", e1), record(2L, "b", e2)), null, null);
        assertThat(p.keys).containsExactly("a", "b");
        assertThat(p.offsets).containsExactly(1L, 2L);
    }

    @Test
    public void batchListenerHandlesEmptyBatch() {
        RecordingProcessor p = new RecordingProcessor(false);
        new LiveFeedBatchListener(p).onMessage(new ArrayList<ConsumerRecord<String, Event>>(), null, null);
        assertThat(p.keys).isEmpty();
    }

    @Test
    public void pojoListenerDelegatesAndSwallowsException() {
        RecordingProcessor ok = new RecordingProcessor(false);
        Event e = Event.builder().build();
        new LiveFeedPojoListener(ok).listen(e, 9, 1, "key", "topic");
        assertThat(ok.keys).containsExactly("key");
        assertThat(ok.offsets).containsExactly(9L);

        RecordingProcessor bad = new RecordingProcessor(true);
        new LiveFeedPojoListener(bad).listen(e, 10, 1, "key2", "topic");
        assertThat(bad.keys).containsExactly("key2");
    }
}
