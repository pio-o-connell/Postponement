package com.postponementsystem.service;

import java.io.IOException;
import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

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
	private final ConcurrentHashMap<String, CopyOnWriteArrayList<SseEmitter>> emitters =
			new ConcurrentHashMap<String, CopyOnWriteArrayList<SseEmitter>>();
	private final ConcurrentHashMap<String, Set<String>> emitterRoles =
			new ConcurrentHashMap<String, Set<String>>();

	public SseEmitter subscribe(String username, List<String> authorities) {
		SseEmitter emitter = new SseEmitter(30 * 60 * 1000L);
		CopyOnWriteArrayList<SseEmitter> userEmitters =
				emitters.computeIfAbsent(username, key -> new CopyOnWriteArrayList<SseEmitter>());
		userEmitters.add(emitter);
		emitterRoles.put(username, Collections.unmodifiableSet(authorities == null
				? Set.<String>of() : Set.copyOf(authorities)));

		Runnable cleanup = () -> remove(username, emitter);
		emitter.onCompletion(cleanup);
		emitter.onTimeout(cleanup);
		emitter.onError(error -> cleanup.run());
		try {
			emitter.send(SseEmitter.event().name("connected")
					.data("{\"message\":\"Notifications connected\"}"));
		} catch (IOException | IllegalStateException e) {
			cleanup.run();
		}
		return emitter;
	}

	private void remove(String username, SseEmitter emitter) {
		CopyOnWriteArrayList<SseEmitter> userEmitters = emitters.get(username);
		if (userEmitters != null) {
			userEmitters.remove(emitter);
			if (userEmitters.isEmpty()) {
				emitters.remove(username, userEmitters);
				emitterRoles.remove(username);
			}
		}
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	public void afterCommit(PostponementNotificationEvent event) {
		PostponementNotificationDto payload = new PostponementNotificationDto(
				event.getEventType(), event.getApplicationId(), event.getStatus(),
				event.getMessage(), Instant.now());
		for (String username : emitters.keySet()) {
			boolean targeted = event.getRecipients().contains(username);
			Set<String> roles = emitterRoles.get(username);
			boolean roleRecipient = roles != null
					&& roles.stream().anyMatch(role -> event.getRoles().contains(role));
			if (!targeted && !roleRecipient) {
				continue;
			}
			for (SseEmitter emitter : emitters.getOrDefault(username,
					new CopyOnWriteArrayList<SseEmitter>())) {
				try {
					emitter.send(SseEmitter.event().name(event.getEventType()).data(payload));
				} catch (IOException | IllegalStateException e) {
					remove(username, emitter);
				}
			}
		}
	}

	public int getConnectionCount() {
		return emitters.values().stream().mapToInt(List::size).sum();
	}
}
