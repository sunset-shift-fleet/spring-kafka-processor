package com.zen.lab.services.program.infra;

import com.zen.lab.services.program.Application;
import com.zen.lab.services.program.consumer.LiveFeedBatchListener;
import com.zen.lab.services.program.consumer.LiveFeedMessageListener;
import com.zen.lab.services.program.infra.service.impl.MicrometerMetricServiceImpl;
import com.zen.lab.services.program.model.Event;
import com.zen.lab.services.program.service.LiveFeedProcessor;
import io.micrometer.core.aop.TimedAspect;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.apache.kafka.common.serialization.Deserializer;
import org.junit.Test;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.listener.AbstractMessageListenerContainer;
import org.springframework.kafka.listener.ConcurrentMessageListenerContainer;

import java.lang.reflect.Field;
import java.time.Duration;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.Assert.fail;

public class InfraCharacterizationTest {

    private static final LiveFeedProcessor NOOP = new LiveFeedProcessor() {
        @Override
        public void process(String key, Event message, long offset) {
        }
    };

    private KafkaConfig config(String impl) throws Exception {
        KafkaConfig c = new KafkaConfig(new LiveFeedMessageListener(NOOP), new LiveFeedBatchListener(NOOP));
        Field f = KafkaConfig.class.getDeclaredField("messageListenerImplementation");
        f.setAccessible(true);
        f.set(c, impl);
        return c;
    }

    @Test
    public void messageListenerContainerUsesRecordAck() throws Exception {
        KafkaConfig c = config("messageListener");
        ConcurrentMessageListenerContainer<String, Event> container = c.sportsFeedListenerContainer();
        assertThat(container.getContainerProperties().getMessageListener()).isInstanceOf(LiveFeedMessageListener.class);
        assertThat(container.getContainerProperties().getAckMode())
                .isEqualTo(AbstractMessageListenerContainer.AckMode.RECORD);
        assertThat(container.getContainerProperties().getTopics()).containsExactly("live-sports-feed");
    }

    @Test
    public void batchListenerContainerKeepsDefaultAck() throws Exception {
        KafkaConfig c = config("batchListener");
        ConcurrentMessageListenerContainer<String, Event> container = c.sportsFeedListenerContainer();
        assertThat(container.getContainerProperties().getMessageListener()).isInstanceOf(LiveFeedBatchListener.class);
        assertThat(container.getContainerProperties().getAckMode())
                .isEqualTo(AbstractMessageListenerContainer.AckMode.BATCH);
    }

    @Test
    public void unknownListenerImplementationFails() throws Exception {
        try {
            config("other").sportsFeedListenerContainer();
            fail("expected Exception");
        } catch (Exception e) {
            assertThat(e.getMessage()).isEqualTo("No listener configured");
        }
    }

    @Test
    public void listenerContainerFactoryIsConfigured() throws Exception {
        Object factory = config("messageListener").kafkaListenerContainerFactory();
        assertThat(factory).isInstanceOf(ConcurrentKafkaListenerContainerFactory.class);
        assertThat(((ConcurrentKafkaListenerContainerFactory<?, ?>) factory)
                .getContainerProperties().getPollTimeout()).isEqualTo(3000L);
    }

    @Test
    public void deserializers() throws Exception {
        KafkaConfig c = config("messageListener");
        Deserializer<String> s = c.stringKeyDeserializer();
        assertThat(s.deserialize("t", "abc".getBytes("UTF-8"))).isEqualTo("abc");
        assertThat(c.jsonValueDeserializer()).isNotNull();
    }

    @Test
    public void metricsConfigCreatesTimedAspect() {
        TimedAspect aspect = new MetricsConfig().timedAspect(new SimpleMeterRegistry());
        assertThat(aspect).isNotNull();
    }

    @Test
    public void applicationIsSpringBootApplication() {
        assertThat(Application.class.isAnnotationPresent(SpringBootApplication.class)).isTrue();
    }

    @Test
    public void metricServiceRecordsIntoRegistry() {
        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        MicrometerMetricServiceImpl service = new MicrometerMetricServiceImpl(registry);

        service.increaseCounter("c", "ignored", "tag");
        service.increaseCounter("c");
        assertThat(registry.get("c").counter().count()).isEqualTo(2.0);

        service.recordLatency("l", Duration.ofMillis(5), "ignored", "tag");
        assertThat(registry.get("l").timer().count()).isEqualTo(1L);
        assertThat(registry.get("l").timer().totalTime(TimeUnit.MILLISECONDS)).isEqualTo(5.0);
        assertThat(registry.get("l").timer().getId().getTags()).isEmpty();

        service.recordHistogram("h", Duration.ofMillis(10), "k", "v");
        assertThat(registry.get("h").timer().count()).isEqualTo(1L);
    }
}
