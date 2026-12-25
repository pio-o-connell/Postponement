package com.postponementsystem.service;

import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import com.postponementsystem.dto.PostponementNotificationDto;

@Service
public class NotificationService {

	private static final Logger logger = LoggerFactory.getLogger(NotificationService.class);
	private final Map<SseEmitter, Subscription> subscriptions = new ConcurrentHashMap<SseEmitter, Subscription>();
	private final ThreadPoolExecutor deliveryExecutor = new ThreadPoolExecutor(2, 2, 0L, TimeUnit.MILLISECONDS,
			new ArrayBlockingQueue<Runnable>(512), runnable -> {
				Thread thread = new Thread(runnable, "notification-delivery");
				thread.setDaemon(true);
				return thread;
			}, new ThreadPoolExecutor.AbortPolicy());

	private record Subscription(String username, Set<String> authorities) {
	}

	public SseEmitter subscribe(String username, List<String> authorities) {
		SseEmitter emitter = new SseEmitter(30 * 60 * 1000L);
		subscriptions.put(emitter, new Subscription(username, Set.copyOf(authorities)));

		Runnable cleanup = () -> subscriptions.remove(emitter);
		emitter.onCompletion(cleanup);
		emitter.onTimeout(() -> {
			cleanup.run();
			emitter.complete();
		});
		emitter.onError(error -> cleanup.run());
		try {
			emitter.send(SseEmitter.event().name("connected")
					.data("{\"message\":\"Notifications connected\"}"));
		} catch (IOException | IllegalStateException e) {
			cleanup.run();
			logger.debug("Could not establish notification stream", e);
		}
		return emitter;
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	public void afterCommit(PostponementNotificationEvent event) {
		if (subscriptions.isEmpty()) {
			return;
		}
		try {
			deliveryExecutor.execute(() -> deliver(event));
		} catch (RejectedExecutionException e) {
			logger.warn("Notification delivery queue is full; a transient event could not be delivered", e);
		}
	}

	private void deliver(PostponementNotificationEvent event) {
		PostponementNotificationDto payload = new PostponementNotificationDto(
				event.getEventType(), event.getApplicationId(), event.getStatus(),
				event.getMessage(), Instant.now());
		for (Map.Entry<SseEmitter, Subscription> entry : subscriptions.entrySet()) {
			Subscription subscription = entry.getValue();
			boolean targeted = event.getRecipients().contains(subscription.username());
			boolean roleRecipient = subscription.authorities().stream().anyMatch(event.getRoles()::contains);
			if (!targeted && !roleRecipient) {
				continue;
			}
			SseEmitter emitter = entry.getKey();
			try {
				emitter.send(SseEmitter.event().name(event.getEventType()).data(payload));
			} catch (IOException | IllegalStateException e) {
				subscriptions.remove(emitter, subscription);
				logger.debug("Notification stream disconnected", e);
			}
		}
	}

	public int getConnectionCount() {
		return subscriptions.size();
	}

	@PreDestroy
	public void shutdown() {
		deliveryExecutor.shutdown();
		subscriptions.keySet().forEach(SseEmitter::complete);
		subscriptions.clear();
	}
}
