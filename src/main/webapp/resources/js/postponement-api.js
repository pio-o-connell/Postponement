/*
 * Selective asynchronous behaviour backed by the REST API (/api/**), added on top of the server-rendered pages.
 * Every page still works without JavaScript: the controls added here are hidden until this script enables them.
 *
 *  - Lecturer applications: load the student's reason and the history in place, and approve or reject a
 *    pending application without reloading the page.
 *  - Student applications: refresh the status of the applications in place.
 *
 * The session cookie authenticates the calls and the CSRF token (page <meta> tags) is sent in the header.
 */
(function () {
	'use strict';

	var context = document.body.getAttribute('data-context-path') || '';

	function meta(name) {
		var element = document.querySelector('meta[name="' + name + '"]');
		return element ? element.getAttribute('content') : '';
	}

	/** Calls the REST API and resolves with the parsed JSON body (or null for 204). */
	function api(method, path, body) {
		var headers = { 'Accept': 'application/json' };
		var options = { method: method, credentials: 'same-origin', headers: headers };
		if (method !== 'GET') {
			headers[meta('_csrf_header') || 'X-CSRF-TOKEN'] = meta('_csrf');
		}
		if (body !== undefined) {
			headers['Content-Type'] = 'application/json';
			options.body = JSON.stringify(body);
		}
		return fetch(context + path, options).then(function (response) {
			if (response.status === 204) {
				return null;
			}
			return response.json().catch(function () { return {}; }).then(function (json) {
				if (!response.ok) {
					var message = json && json.message ? json.message : 'The request failed (' + response.status + ').';
					if (json && json.fieldErrors && json.fieldErrors.length) {
						message = json.fieldErrors.map(function (e) { return e.message; }).join(' ');
					}
					var error = new Error(message);
					error.status = response.status;
					throw error;
				}
				return json;
			});
		});
	}

	function text(element, value) {
		element.textContent = value === null || value === undefined ? '' : value;
		return element;
	}

	function format(instant) {
		if (!instant) {
			return '';
		}
		return new Date(instant).toLocaleString(undefined, { day: '2-digit', month: 'short', year: 'numeric',
			hour: '2-digit', minute: '2-digit' });
	}

	function notify(message, warning) {
		var box = document.getElementById('apiNotice') || document.getElementById('notificationNotice');
		if (!box) {
			return;
		}
		box.className = warning ? 'notice notice-warning' : 'notice';
		text(box, message);
		box.hidden = false;
	}

	function statusClass(label) {
		return 'status status-' + String(label).toLowerCase().split(' ')[0];
	}

	function setStatus(cell, label) {
		var badge = cell.querySelector('.status') || cell.appendChild(document.createElement('span'));
		badge.className = statusClass(label);
		text(badge, label);
	}

	function enable() {
		document.querySelectorAll('.js-only').forEach(function (element) {
			element.hidden = false;
		});
	}

	// ----- Lecturer: details and decisions -----

	function addDetailRow(row, dto, history) {
		var columns = row.children.length;
		var detail = document.createElement('tr');
		detail.className = 'row-details';
		detail.setAttribute('data-details-for', dto.id);
		var cell = detail.appendChild(document.createElement('td'));
		cell.colSpan = columns;

		var reason = cell.appendChild(document.createElement('p'));
		reason.appendChild(document.createElement('strong')).textContent = 'Reason given by the student: ';
		reason.appendChild(document.createTextNode(dto.reason || 'No reason recorded.'));
		if (dto.studentEmail) {
			var contact = cell.appendChild(document.createElement('p'));
			contact.appendChild(document.createElement('strong')).textContent = 'Student email: ';
			contact.appendChild(document.createTextNode(dto.studentEmail));
		}
		var list = cell.appendChild(document.createElement('ul'));
		list.className = 'history-list';
		history.forEach(function (entry) {
			var item = list.appendChild(document.createElement('li'));
			item.textContent = format(entry.createdAt) + ' - ' + entry.eventType + (entry.actor ? ' by ' + entry.actor : '')
				+ (entry.newValue ? ': ' + entry.newValue : '') + (entry.reason ? ' (' + entry.reason + ')' : '');
		});
		row.parentNode.insertBefore(detail, row.nextSibling);
	}

	function toggleDetails(button) {
		var row = button.closest('tr');
		var id = button.getAttribute('data-api-details');
		var existing = document.querySelector('tr[data-details-for="' + id + '"]');
		if (existing) {
			existing.parentNode.removeChild(existing);
			button.setAttribute('aria-expanded', 'false');
			return;
		}
		button.disabled = true;
		Promise.all([api('GET', '/api/postponements/' + id), api('GET', '/api/postponements/' + id + '/history')])
			.then(function (results) {
				addDetailRow(row, results[0], results[1]);
				button.setAttribute('aria-expanded', 'true');
			})
			.catch(function (error) { notify('The details could not be loaded: ' + error.message, true); })
			.then(function () { button.disabled = false; });
	}

	function applyDecision(row, dto) {
		var statusCell = row.querySelector('[data-status-cell]');
		if (statusCell) {
			setStatus(statusCell, dto.statusLabel);
		}
		row.querySelectorAll('[data-api-decision]').forEach(function (button) {
			button.parentNode.removeChild(button);
		});
		var review = row.querySelector('a.pill-edit');
		if (review) {
			review.className = 'pill pill-view';
			text(review, 'View');
		}
		row.classList.add('row-updated');
	}

	function decide(button, rejectionReason) {
		var row = button.closest('tr');
		var id = row.getAttribute('data-posting-id');
		var body = { decision: button.getAttribute('data-api-decision') };
		if (rejectionReason) {
			body.rejectionReason = rejectionReason;
		}
		return api('PUT', '/api/postponements/' + id + '/decision', body).then(function (dto) {
			applyDecision(row, dto);
			notify('The decision on application ' + id + ' has been recorded: ' + dto.statusLabel + '.');
		});
	}

	function setupLecturerTable() {
		var table = document.getElementById('lecturerApplicationsTable');
		if (!table) {
			return;
		}
		var dialog = document.getElementById('rejectDialog');
		var pending = null;

		table.addEventListener('click', function (event) {
			var detailsButton = event.target.closest('[data-api-details]');
			if (detailsButton) {
				toggleDetails(detailsButton);
				return;
			}
			var decision = event.target.closest('[data-api-decision]');
			if (!decision) {
				return;
			}
			if (decision.getAttribute('data-api-decision') === 'REJECTED') {
				if (!dialog || typeof dialog.showModal !== 'function') {
					return;
				}
				pending = decision;
				dialog.querySelector('textarea').value = '';
				text(dialog.querySelector('[data-text="student"]'),
					decision.closest('tr').children[0].textContent);
				dialog.showModal();
				return;
			}
			decision.disabled = true;
			decide(decision).catch(function (error) {
				decision.disabled = false;
				notify('The decision could not be recorded: ' + error.message, true);
			});
		});

		if (dialog) {
			dialog.querySelector('form').addEventListener('submit', function (event) {
				event.preventDefault();
				var reason = dialog.querySelector('textarea').value.trim();
				if (!reason) {
					text(dialog.querySelector('[data-error]'), 'A reason is required when rejecting an application.');
					return;
				}
				text(dialog.querySelector('[data-error]'), '');
				var button = pending;
				dialog.close();
				decide(button, reason).catch(function (error) {
					notify('The decision could not be recorded: ' + error.message, true);
				});
			});
		}
	}

	// ----- Student: status refresh -----

	function refreshStudentApplications(button) {
		if (button) {
			button.disabled = true;
		}
		Promise.all([api('GET', '/api/postponements/mine'), api('GET', '/api/programme-applications/mine')])
			.then(function (results) {
				results[0].forEach(function (dto) {
					var row = document.querySelector('tr[data-module-id="' + dto.id + '"]');
					if (!row) {
						return;
					}
					setStatus(row.querySelector('[data-status-cell]'), dto.statusLabel);
					var decision = row.querySelector('[data-decision-cell]');
					if (decision) {
						text(decision, dto.status === 'APPROVED' ? 'Approved'
							: dto.status === 'REJECTED' ? 'Rejected' + (dto.rejectionReason ? ': ' + dto.rejectionReason : '')
							: '\u2013');
					}
					if (dto.status !== 'PENDING') {
						row.querySelectorAll('[data-dialog="withdrawModule"]').forEach(function (withdraw) {
							withdraw.parentNode.removeChild(withdraw);
						});
					}
				});
				results[1].forEach(function (dto) {
					var row = document.querySelector('tr[data-group-id="' + dto.groupId + '"]');
					if (row) {
						setStatus(row.querySelector('[data-status-cell]'), dto.overallStatus);
					}
				});
				notify('Status updated at ' + new Date().toLocaleTimeString() + '.');
			})
			.catch(function (error) { notify('The status could not be refreshed: ' + error.message, true); })
			.then(function () { if (button) { button.disabled = false; } });
	}

	function setupStudentPage() {
		var button = document.getElementById('refreshApplications');
		if (!button) {
			return;
		}
		button.addEventListener('click', function () { refreshStudentApplications(button); });
		document.addEventListener('visibilitychange', function () {
			if (!document.hidden) {
				refreshStudentApplications(button);
			}
		});
	}

	function connectNotifications() {
		if (!window.EventSource || !document.querySelector('meta[name="notifications-enabled"]')) {
			return;
		}
		var source = new EventSource(context + '/notifications/stream', { withCredentials: true });
		var eventNames = [
			'application-submitted',
			'application-status-changed',
			'application-status-corrected',
			'application-withdrawn',
			'application-reassigned',
			'application-archived',
			'application-restored'
		];
		eventNames.forEach(function (eventName) {
			source.addEventListener(eventName, function (event) {
				var payload = {};
				try {
					payload = JSON.parse(event.data);
				} catch (ignore) {
					return;
				}
				notify(payload.message || 'A postponement application has changed.');
				if (document.getElementById('moduleApplicationsTable')
						|| document.getElementById('programmeApplicationsTable')) {
					refreshStudentApplications(null);
				} else if (document.getElementById('lecturerApplicationsTable')
						&& eventName !== 'application-status-changed') {
					window.setTimeout(function () { window.location.reload(); }, 250);
				}
			});
		});
		window.addEventListener('beforeunload', function () { source.close(); });
	}

	function init() {
		enable();
		setupLecturerTable();
		setupStudentPage();
		connectNotifications();
	}

	if (document.readyState === 'loading') {
		document.addEventListener('DOMContentLoaded', init);
	} else {
		init();
	}
}());
