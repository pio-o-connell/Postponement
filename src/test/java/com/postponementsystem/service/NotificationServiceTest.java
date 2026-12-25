package com.postponementsystem.service;

import static org.junit.Assert.assertEquals;

import java.util.List;

import org.junit.Test;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

public class NotificationServiceTest {

	@Test
	public void tracksSubscriptions() {
		NotificationService service = new NotificationService();
		SseEmitter first = service.subscribe("L001", List.of("ROLE_LECTURER"));
		SseEmitter second = service.subscribe("L001", List.of("ROLE_LECTURER"));

		assertEquals(2, service.getConnectionCount());
		first.complete();
		second.complete();
	}
}
