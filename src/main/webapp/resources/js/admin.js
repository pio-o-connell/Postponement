/*
 * Small, dependency-free behaviour for the administrator and student screens:
 *  - action pills open <dialog> popups (view, edit, delete confirmation, add new);
 *  - popup fields are pre-populated from the data-* attributes of the clicked pill;
 *  - searchable selection lists, and rejection-reason handling on the decision form.
 */
(function () {
	'use strict';

	function fill(dialog, data) {
		Object.keys(data).forEach(function (key) {
			if (key === 'dialog' || key === 'fetchUrl') {
				return;
			}
			var value = data[key];
			dialog.querySelectorAll('[name="' + key + '"]').forEach(function (field) {
				if (field.type === 'checkbox' && field.value === 'on') {
					field.checked = value === 'true';
				} else if (field.type !== 'checkbox' && field.type !== 'radio') {
					field.value = value;
				}
			});
			dialog.querySelectorAll('[data-text="' + key + '"]').forEach(function (element) {
				element.textContent = value;
			});
		});
		if (data.roles !== undefined) {
			var roles = data.roles.split(',');
			dialog.querySelectorAll('input[type="checkbox"][name="roles"]').forEach(function (box) {
				box.checked = roles.indexOf(box.value) !== -1;
			});
		}
		dialog.querySelectorAll('form[data-action-template]').forEach(function (form) {
			form.action = form.getAttribute('data-action-template').replace(/\{(\w+)\}/g, function (match, name) {
				return encodeURIComponent(data[name] === undefined ? '' : data[name]);
			});
		});
	}

	function openDialog(trigger) {
		var dialog = document.getElementById(trigger.getAttribute('data-dialog'));
		if (!dialog || typeof dialog.showModal !== 'function') {
			return;
		}
		var data = {};
		Object.keys(trigger.dataset).forEach(function (key) {
			data[key] = trigger.dataset[key];
		});
		dialog.querySelectorAll('form').forEach(function (form) {
			form.reset();
		});
		fill(dialog, data);
		var url = trigger.getAttribute('data-fetch-url');
		var container = dialog.querySelector('[data-fragment]');
		if (url && container) {
			container.textContent = 'Loading...';
			fetch(url, { credentials: 'same-origin', headers: { 'X-Requested-With': 'fetch' } })
				.then(function (response) {
					if (!response.ok) {
						throw new Error('failed');
					}
					return response.text();
				})
				.then(function (html) {
					container.innerHTML = html;
				})
				.catch(function () {
					container.textContent = 'The details could not be loaded.';
				});
		}
		dialog.showModal();
		var first = dialog.querySelector('input:not([type="hidden"]):not([readonly]), select, textarea');
		if (first) {
			first.focus();
		}
	}

	document.addEventListener('click', function (event) {
		var dismiss = event.target.closest('[data-dismiss-notice]');
		if (dismiss) {
			var notice = dismiss.closest('.flash-notice');
			if (notice) {
				notice.remove();
			}
			return;
		}
		var opener = event.target.closest('[data-dialog]');
		if (opener) {
			event.preventDefault();
			openDialog(opener);
			return;
		}
		var closer = event.target.closest('[data-close-dialog]');
		if (closer) {
			event.preventDefault();
			var dialog = closer.closest('dialog');
			if (dialog) {
				dialog.close();
			}
			return;
		}
		if (event.target.tagName === 'DIALOG') {
			event.target.close();
		}
	});

	// Review step: forms marked data-review-dialog show a summary the student must confirm before the
	// application is sent. Without JavaScript or <dialog> support the form simply submits as normal.
	document.addEventListener('submit', function (event) {
		var form = event.target;
		var dialogId = form.getAttribute && form.getAttribute('data-review-dialog');
		if (!dialogId) {
			return;
		}
		var dialog = document.getElementById(dialogId);
		if (!dialog || typeof dialog.showModal !== 'function') {
			return;
		}
		event.preventDefault();
		dialog.querySelectorAll('[data-review-from]').forEach(function (target) {
			var field = form.elements[target.getAttribute('data-review-from')];
			var text = '';
			if (field) {
				if (field.type === 'file') {
					text = field.files && field.files.length ? field.files[0].name : '';
				} else if (field.tagName === 'SELECT') {
					text = field.selectedIndex >= 0 ? field.options[field.selectedIndex].text : '';
				} else {
					text = field.value;
				}
			}
			target.textContent = text;
		});
		dialog.reviewForm = form;
		dialog.showModal();
	});

	document.addEventListener('click', function (event) {
		var confirm = event.target.closest && event.target.closest('[data-confirm-submit]');
		if (!confirm) {
			return;
		}
		event.preventDefault();
		var dialog = confirm.closest('dialog');
		if (dialog && dialog.reviewForm) {
			confirm.disabled = true;
			dialog.reviewForm.submit();
		}
	});

	document.addEventListener('input', function (event) {
		var filter = event.target.getAttribute && event.target.getAttribute('data-filter-select');
		if (!filter) {
			return;
		}
		var select = document.getElementById(filter);
		if (!select) {
			return;
		}
		var term = event.target.value.trim().toLowerCase();
		Array.prototype.forEach.call(select.options, function (option) {
			option.hidden = term !== '' && option.value !== '' && option.text.toLowerCase().indexOf(term) === -1;
		});
	});

	document.addEventListener('change', function (event) {
		var target = event.target;
		if (target.matches && target.matches('select[data-reject-toggle]')) {
			var reason = document.getElementById(target.getAttribute('data-reject-toggle'));
			if (reason) {
				reason.required = target.value === 'Rejected';
			}
		}
		if (target.matches && target.matches('select[data-person-select]')) {
			var option = target.options[target.selectedIndex];
			var role = option ? option.getAttribute('data-role') : null;
			var form = target.closest('form');
			if (form && role) {
				form.querySelectorAll('input[type="checkbox"][name="roles"]').forEach(function (box) {
					box.checked = box.value === role;
				});
			}
		}
	});
}());
