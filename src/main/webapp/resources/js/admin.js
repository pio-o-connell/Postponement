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

	function loadFragment(container, url) {
		var requestId = (container.fragmentRequestId || 0) + 1;
		container.fragmentRequestId = requestId;
		container.textContent = 'Loading...';
		return fetch(url, { credentials: 'same-origin', headers: { 'X-Requested-With': 'fetch' } })
			.then(function (response) {
				if (!response.ok || response.redirected) {
					throw new Error('failed');
				}
				return response.text();
			})
			.then(function (html) {
				if (container.fragmentRequestId === requestId) {
					container.innerHTML = html;
				}
			})
			.catch(function () {
				if (container.fragmentRequestId === requestId) {
					container.textContent = 'The details could not be loaded.';
				}
			});
	}

	function loadRegistrationPicker(form) {
		var url = new URL(form.action, window.location.href);
		url.search = new URLSearchParams(new FormData(form)).toString();
		loadFragment(form.closest('[data-fragment]'), url.toString());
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
		var addModules = dialog.querySelector('[data-add-student-modules]');
		if (addModules) {
			addModules.fragmentRequestId = (addModules.fragmentRequestId || 0) + 1;
			addModules.textContent = 'Select a programme to see its modules.';
			dialog.querySelectorAll('button[type="submit"], input[type="submit"]').forEach(function (button) {
				button.disabled = false;
			});
		}
		fill(dialog, data);
		var personalForm = dialog.querySelector('[data-student-personal-form]');
		if (personalForm) {
			personalForm.querySelectorAll('input:not([type="hidden"])').forEach(function (field) {
				field.dataset.initialValue = field.value;
			});
			dialog.dataset.registrationDirty = 'false';
		}
		var url = trigger.getAttribute('data-fetch-url');
		var container = dialog.querySelector('[data-fragment]');
		if (url && container) {
			loadFragment(container, url);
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

	document.addEventListener('DOMContentLoaded', function () {
		document.querySelectorAll('form[data-review-dialog]').forEach(function (form) {
			var dialog = document.getElementById(form.getAttribute('data-review-dialog'));
			if (!dialog || typeof dialog.showModal !== 'function') {
				var fallback = form.querySelector('[data-payment-fallback]');
				var continueButton = form.querySelector('[data-review-continue]');
				if (fallback) fallback.hidden = false;
				if (continueButton) continueButton.hidden = true;
			}
		});
	});

	// Review step: the chosen payment action submits the original form and PDF.
	document.addEventListener('submit', function (event) {
		var form = event.target;
		var editDialog = form.closest && form.closest('#editStudent');
		if (editDialog && form.matches('form[data-registration-save="true"]')) {
			var personalInputs = editDialog.querySelectorAll('[data-student-personal-form] input:not([type="hidden"])');
			var personalDirty = Array.prototype.some.call(personalInputs, function (field) {
				return field.value !== field.dataset.initialValue;
			});
			if (personalDirty && !window.confirm('Personal details have unsaved changes. Continue without saving them?')) {
				event.preventDefault();
				return;
			}
		}
		if (editDialog && form.matches('form[data-student-personal-form]')
				&& editDialog.dataset.registrationDirty === 'true'
				&& !window.confirm('Programme or module changes have not been saved. Continue without saving them?')) {
			event.preventDefault();
			return;
		}
		if (form.matches && form.matches('form[data-registration-picker="true"]')) {
			event.preventDefault();
			loadRegistrationPicker(form);
			return;
		}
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
			var choice = dialog.reviewForm.querySelector('[data-payment-choice]');
			if (!choice || dialog.reviewForm.dataset.submitting === 'true') return;
			choice.value = confirm.getAttribute('data-confirm-submit');
			choice.disabled = false;
			dialog.reviewForm.dataset.submitting = 'true';
			dialog.querySelectorAll('[data-confirm-submit]').forEach(function (button) { button.disabled = true; });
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
		if (target.matches && target.matches('select[data-add-student-programme]')) {
			var addForm = target.form;
			var modules = addForm.querySelector('[data-add-student-modules]');
			var submitButtons = addForm.querySelectorAll('button[type="submit"], input[type="submit"]');
			if (!target.value) {
				modules.fragmentRequestId = (modules.fragmentRequestId || 0) + 1;
				modules.textContent = 'Select a programme to see its modules.';
				submitButtons.forEach(function (button) { button.disabled = false; });
				return;
			}
			var optionsUrl = new URL(target.dataset.optionsUrl, window.location.href);
			optionsUrl.searchParams.set('programmeId', target.value);
			submitButtons.forEach(function (button) { button.disabled = true; });
			var request = loadFragment(modules, optionsUrl.toString());
			var requestId = modules.fragmentRequestId;
			request.then(function () {
				if (modules.fragmentRequestId === requestId) {
					submitButtons.forEach(function (button) { button.disabled = false; });
				}
			});
			return;
		}
		var editDialog = target.closest && target.closest('#editStudent');
		if (editDialog && target.matches
				&& target.matches('select[data-registration-programme], input[name="crns"]')) {
			editDialog.dataset.registrationDirty = 'true';
		}
		if (target.matches && target.matches('select[data-registration-programme]')) {
			if (target.form.matches('form[data-registration-picker="true"]')) {
				loadRegistrationPicker(target.form);
			} else {
				target.form.submit();
			}
			return;
		}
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
