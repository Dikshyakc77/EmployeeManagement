'use strict';

const API_BASE_URL = '/api/v1/employees';
const PAGE_SIZE = 20;

const elements = {
  activeCount: document.querySelector('#active-count'),
  addButton: document.querySelector('#add-employee-button'),
  cancelFormButton: document.querySelector('#cancel-form-button'),
  count: document.querySelector('#employee-count'),
  dashboardMessage: document.querySelector('#dashboard-message'),
  dashboardPage: document.querySelector('#dashboard-page'),
  detailsContent: document.querySelector('#employee-details-content'),
  detailsDialog: document.querySelector('#employee-details-dialog'),
  employeesPage: document.querySelector('#employees-page'),
  employeeForm: document.querySelector('#employee-form'),
  employeeList: document.querySelector('#employee-list'),
  filterActiveBadge: document.querySelector('#filter-active-badge'),
  filterClearButton: document.querySelector('#clear-filters-button'),
  filterDepartment: document.querySelector('#filter-department'),
  filterEndDate: document.querySelector('#filter-end-date'),
  filterForm: document.querySelector('#advanced-filter-form'),
  filterJobTitle: document.querySelector('#filter-job-title'),
  filterMaxSalary: document.querySelector('#filter-max-salary'),
  filterMinSalary: document.querySelector('#filter-min-salary'),
  filterStartDate: document.querySelector('#filter-start-date'),
  filterStatus: document.querySelector('#filter-status'),
  formHeading: document.querySelector('#form-heading'),
  formPanel: document.querySelector('#employee-form-panel'),
  inactiveCount: document.querySelector('#inactive-count'),
  loadingState: document.querySelector('#loading-state'),
  nextPageButton: document.querySelector('#next-page'),
  notification: document.querySelector('#notification'),
  onLeaveCount: document.querySelector('#on-leave-count'),
  pageSummary: document.querySelector('#page-summary'),
  pagination: document.querySelector('#pagination'),
  previousPageButton: document.querySelector('#previous-page'),
  saveButton: document.querySelector('#save-employee-button'),
  search: document.querySelector('#employee-search'),
  routeLinks: document.querySelectorAll('[data-route]')
};

function createEmptyFilters() {
  return {
    department: '',
    jobTitle: '',
    status: '',
    minSalary: '',
    maxSalary: '',
    startDate: '',
    endDate: ''
  };
}

const state = {
  currentPage: 0,
  totalPages: 0,
  currentRoute: null,
  dashboardDirty: true,
  dashboardRequestId: 0,
  editingId: null,
  filters: createEmptyFilters(),
  searchTerm: '',
  searchTimer: null,
  listRequestId: 0,
  listController: null,
  notificationTimer: null
};

class ApiError extends Error {
  constructor(message, status, fieldErrors = {}) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
    this.fieldErrors = fieldErrors;
  }
}

async function apiRequest(path = '', options = {}) {
  const headers = new Headers({ Accept: 'application/json' });
  const requestOptions = {
    method: options.method || 'GET',
    headers
  };

  if (options.body !== undefined) {
    headers.set('Content-Type', 'application/json');
    requestOptions.body = JSON.stringify(options.body);
  }
  if (options.signal) {
    requestOptions.signal = options.signal;
  }

  let response;
  try {
    response = await fetch(`${API_BASE_URL}${path}`, requestOptions);
  } catch (error) {
    if (error.name === 'AbortError') {
      throw error;
    }
    throw new Error(
      `Could not reach the employee API. Check that the backend is running at ${API_BASE_URL} and that this frontend origin is allowed by CORS.`
    );
  }

  if (response.status === 204) {
    return null;
  }

  const responseText = await response.text();
  let payload = null;
  if (responseText) {
    try {
      payload = JSON.parse(responseText);
    } catch (error) {
      if (response.ok) {
        throw new Error('The employee API returned a response that was not valid JSON.');
      }
    }
  }

  if (!response.ok) {
    throw new ApiError(
      payload && payload.message
        ? payload.message
        : `The request failed with status ${response.status}.`,
      response.status,
      payload && payload.fieldErrors ? payload.fieldErrors : {}
    );
  }

  if (!payload || payload.success !== true || !Object.prototype.hasOwnProperty.call(payload, 'data')) {
    throw new Error('The employee API response did not match the expected response format.');
  }

  return payload;
}

function showNotification(message, type = 'success') {
  window.clearTimeout(state.notificationTimer);
  elements.notification.textContent = message;
  elements.notification.className = `notification notification-${type}`;
  elements.notification.setAttribute('role', type === 'error' ? 'alert' : 'status');
  elements.notification.hidden = false;

  if (type !== 'error') {
    state.notificationTimer = window.setTimeout(() => {
      elements.notification.hidden = true;
    }, 5000);
  }
}

function clearNotification() {
  window.clearTimeout(state.notificationTimer);
  elements.notification.hidden = true;
  elements.notification.textContent = '';
}

function setLoading(isLoading) {
  elements.loadingState.hidden = !isLoading;
  elements.loadingState.textContent = isLoading ? 'Loading employees...' : '';
  elements.pagination.hidden = isLoading || state.totalPages <= 1;
}

function setEmptyState(message, isError = false) {
  const row = document.createElement('tr');
  const cell = document.createElement('td');
  cell.className = 'empty-cell';
  cell.colSpan = 5;

  const icon = document.createElement('span');
  icon.className = 'empty-icon';
  icon.setAttribute('aria-hidden', 'true');
  icon.textContent = isError ? '!' : '▤';

  const title = document.createElement('strong');
  title.textContent = message;
  const description = document.createElement('span');
  description.textContent = isError
    ? 'Check the API connection and try again.'
    : hasActiveFilters() || state.searchTerm
      ? 'Try a different keyword or adjust the advanced filters.'
      : 'There are no employees in the directory yet.';

  cell.append(icon, title, description);
  if (isError) {
    const retryButton = document.createElement('button');
    retryButton.type = 'button';
    retryButton.className = 'inline-retry';
    retryButton.textContent = 'Try again';
    retryButton.addEventListener('click', () => loadEmployees(state.currentPage));
    cell.append(retryButton);
  }

  row.append(cell);
  elements.employeeList.replaceChildren(row);
}

function formatName(employee) {
  return [employee.firstName, employee.lastName].filter(Boolean).join(' ');
}

function appendTextCell(row, value) {
  const cell = document.createElement('td');
  cell.textContent = value === null || value === undefined || value === '' ? '—' : String(value);
  row.append(cell);
  return cell;
}

function createActionButton(action, employee) {
  const button = document.createElement('button');
  const name = formatName(employee) || `employee ${employee.id}`;
  button.type = 'button';
  button.className = 'row-action';
  button.dataset.action = action;
  button.dataset.employeeId = String(employee.id);
  button.textContent = action[0].toUpperCase() + action.slice(1);
  button.setAttribute('aria-label', `${button.textContent} ${name}`);
  return button;
}

function renderEmployees(employees) {
  if (employees.length === 0) {
    setEmptyState(hasActiveFilters() || state.searchTerm
      ? 'No matching employees'
      : 'No employee records found');
    return;
  }

  const rows = employees.map((employee) => {
    const row = document.createElement('tr');
    const identityCell = document.createElement('td');
    const identity = document.createElement('div');
    identity.className = 'employee-identity';

    const name = document.createElement('strong');
    name.textContent = formatName(employee) || 'Unnamed employee';
    const email = document.createElement('span');
    email.textContent = employee.email || '—';
    const id = document.createElement('small');
    id.textContent = `ID ${employee.id}`;

    identity.append(name, email, id);
    identityCell.append(identity);
    row.append(identityCell);
    appendTextCell(row, employee.department);
    appendTextCell(row, employee.jobTitle);

    const statusCell = document.createElement('td');
    const status = document.createElement('span');
    const statusValue = String(employee.status || 'UNKNOWN').toUpperCase();
    status.className = `status-pill status-${statusValue.toLowerCase().replace(/[^a-z_]/g, '')}`;
    status.textContent = statusValue.replace('_', ' ');
    statusCell.append(status);
    row.append(statusCell);

    const actions = document.createElement('td');
    const actionGroup = document.createElement('div');
    actionGroup.className = 'row-actions';
    actionGroup.append(
      createActionButton('view', employee),
      createActionButton('edit', employee),
      createActionButton('delete', employee)
    );
    actions.append(actionGroup);
    row.append(actions);
    return row;
  });

  elements.employeeList.replaceChildren(...rows);
}

function updatePagination(page) {
  state.currentPage = page.page;
  state.totalPages = page.totalPages;
  elements.pageSummary.textContent =
    `Page ${page.totalPages === 0 ? 1 : page.page + 1} of ${Math.max(page.totalPages, 1)} · ${page.totalElements} employees`;
  elements.previousPageButton.disabled = page.first;
  elements.nextPageButton.disabled = page.last;
  elements.pagination.hidden = page.totalPages <= 1;
}

function readPageResponse(result) {
  const page = result && result.data;
  if (!page || !Array.isArray(page.content) || typeof page.totalElements !== 'number'
      || typeof page.totalPages !== 'number' || typeof page.page !== 'number'
      || typeof page.first !== 'boolean' || typeof page.last !== 'boolean') {
    throw new Error('The employee API returned an invalid page of employees.');
  }
  return page;
}

async function loadDashboardStats() {
  const requestId = ++state.dashboardRequestId;
  state.dashboardDirty = false;
  elements.dashboardMessage.classList.remove('has-error');
  elements.dashboardMessage.textContent = 'Loading employee statistics...';
  elements.count.textContent = '—';
  elements.activeCount.textContent = '—';
  elements.inactiveCount.textContent = '—';
  elements.onLeaveCount.textContent = '—';

  try {
    const result = await apiRequest('/statistics');
    const statistics = result && result.data;
    if (!statistics || typeof statistics.totalEmployees !== 'number'
        || typeof statistics.activeEmployees !== 'number'
        || typeof statistics.inactiveEmployees !== 'number'
        || typeof statistics.employeesOnLeave !== 'number') {
      throw new Error('The employee API returned invalid employee statistics.');
    }

    if (requestId !== state.dashboardRequestId) {
      return;
    }

    elements.count.textContent = String(statistics.totalEmployees);
    elements.activeCount.textContent = String(statistics.activeEmployees);
    elements.inactiveCount.textContent = String(statistics.inactiveEmployees);
    elements.onLeaveCount.textContent = String(statistics.employeesOnLeave);
    elements.dashboardMessage.textContent =
      `Status totals cover all ${statistics.totalEmployees} employee records.`;
  } catch (error) {
    if (requestId !== state.dashboardRequestId) {
      return;
    }
    state.dashboardDirty = true;
    elements.dashboardMessage.classList.add('has-error');
    elements.dashboardMessage.textContent = 'Employee statistics could not be loaded.';
    if (state.currentRoute === 'dashboard') {
      showNotification(error.message, 'error');
    }
  }
}

function markDashboardDirty() {
  state.dashboardDirty = true;
  state.dashboardRequestId += 1;
  if (state.currentRoute === 'dashboard') {
    loadDashboardStats();
  }
}

function renderCurrentRoute() {
  const route = window.location.hash === '#employees' ? 'employees' : 'dashboard';
  const routeChanged = route !== state.currentRoute;
  state.currentRoute = route;

  elements.dashboardPage.hidden = route !== 'dashboard';
  elements.employeesPage.hidden = route !== 'employees';
  elements.routeLinks.forEach((link) => {
    if (link.dataset.route === route) {
      link.setAttribute('aria-current', 'page');
    } else {
      link.removeAttribute('aria-current');
    }
  });

  if (route === 'dashboard' && (routeChanged || state.dashboardDirty)) {
    loadDashboardStats();
  } else if (route === 'employees' && routeChanged) {
    loadEmployees(0);
  }
}

function readFilterValues() {
  return {
    department: elements.filterDepartment.value.trim(),
    jobTitle: elements.filterJobTitle.value.trim(),
    status: elements.filterStatus.value,
    minSalary: elements.filterMinSalary.value.trim(),
    maxSalary: elements.filterMaxSalary.value.trim(),
    startDate: elements.filterStartDate.value,
    endDate: elements.filterEndDate.value
  };
}

function hasActiveFilters() {
  return Object.values(state.filters).some((value) => value !== '');
}

function updateFilterBadge() {
  const activeCount = Object.values(state.filters).filter(Boolean).length;
  elements.filterActiveBadge.hidden = activeCount === 0;
  elements.filterActiveBadge.textContent = `${activeCount} active`;
}

function clearFilterFieldError(input) {
  input.setCustomValidity('');
  input.removeAttribute('aria-invalid');
  const errorElement = elements.filterForm.querySelector(`[data-filter-error-for="${input.name}"]`);
  if (errorElement) {
    errorElement.textContent = '';
  }
}

function clearFilterErrors() {
  elements.filterForm.querySelectorAll('input, select').forEach(clearFilterFieldError);
}

function setFilterError(input, message) {
  input.setCustomValidity(message);
  input.setAttribute('aria-invalid', 'true');
  const errorElement = elements.filterForm.querySelector(`[data-filter-error-for="${input.name}"]`);
  if (errorElement) {
    errorElement.textContent = message;
  }
}

function validateFilters() {
  clearNotification();
  clearFilterErrors();

  const { minSalary, maxSalary, startDate, endDate } = readFilterValues();
  const minimum = minSalary === '' ? null : Number(minSalary);
  const maximum = maxSalary === '' ? null : Number(maxSalary);
  let isValid = true;

  if (minSalary !== '' && (!Number.isFinite(minimum) || minimum < 0)) {
    setFilterError(elements.filterMinSalary, 'Minimum salary must be zero or greater.');
    isValid = false;
  }
  if (maxSalary !== '' && (!Number.isFinite(maximum) || maximum < 0)) {
    setFilterError(elements.filterMaxSalary, 'Maximum salary must be zero or greater.');
    isValid = false;
  }
  if (minimum !== null && maximum !== null && Number.isFinite(minimum) && Number.isFinite(maximum)
      && minimum > maximum) {
    setFilterError(elements.filterMaxSalary,
      'Maximum salary must be greater than or equal to minimum salary.');
    isValid = false;
  }
  if (startDate && endDate && startDate > endDate) {
    setFilterError(elements.filterEndDate,
      'Joining date to must be on or after joining date from.');
    isValid = false;
  }

  if (!isValid) {
    showNotification('Please correct the highlighted filter values.', 'error');
  }
  return isValid;
}

function markBackendFilterError(message) {
  const normalized = (message || '').toLowerCase();
  const fields = [
    ['minsalary', elements.filterMinSalary],
    ['maxsalary', elements.filterMaxSalary],
    ['startdate', elements.filterStartDate],
    ['enddate', elements.filterEndDate],
    ['status', elements.filterStatus],
    ['department', elements.filterDepartment],
    ['job title', elements.filterJobTitle]
  ];
  fields.forEach(([token, input]) => {
    if (normalized.includes(token)) {
      setFilterError(input, message);
    }
  });
}

function applyFilters(event) {
  if (event) {
    event.preventDefault();
  }
  window.clearTimeout(state.searchTimer);
  if (!validateFilters()) {
    return;
  }

  state.filters = readFilterValues();
  updateFilterBadge();
  loadEmployees(0);
}

function clearFilters() {
  window.clearTimeout(state.searchTimer);
  clearNotification();
  elements.filterForm.reset();
  clearFilterErrors();
  elements.search.value = '';
  state.searchTerm = '';
  state.filters = createEmptyFilters();
  updateFilterBadge();
  loadEmployees(0);
}

function buildEmployeeQuery(pageNumber) {
  const query = new URLSearchParams();
  state.searchTerm = elements.search.value.trim();

  if (state.searchTerm) {
    query.set('keyword', state.searchTerm);
  }
  Object.entries(state.filters).forEach(([name, value]) => {
    if (value !== '') {
      query.set(name, value);
    }
  });

  query.set('page', String(pageNumber));
  query.set('size', String(PAGE_SIZE));
  query.set('sort', 'id,asc');
  return query;
}

async function loadEmployees(pageNumber = 0) {
  if (state.listController) {
    state.listController.abort();
  }

  const requestId = ++state.listRequestId;
  const controller = new AbortController();
  state.listController = controller;
  const path = `?${buildEmployeeQuery(pageNumber).toString()}`;

  clearNotification();
  setLoading(true);
  elements.employeeList.replaceChildren();

  try {
    const result = await apiRequest(path, { signal: controller.signal });
    const page = readPageResponse(result);
    if (requestId !== state.listRequestId) {
      return false;
    }
    if (page.totalPages > 0 && pageNumber >= page.totalPages) {
      return await loadEmployees(page.totalPages - 1);
    }

    updatePagination(page);
    renderEmployees(page.content);
    return true;
  } catch (error) {
    if (error.name === 'AbortError' || requestId !== state.listRequestId) {
      return false;
    }
    if (error instanceof ApiError && error.status === 400) {
      markBackendFilterError(error.message);
    }
    setEmptyState('Unable to load employees', true);
    showNotification(error.message, 'error');
    return false;
  } finally {
    if (requestId === state.listRequestId) {
      setLoading(false);
    }
  }
}

function clearFieldErrors() {
  elements.employeeForm.querySelectorAll('[data-error-for]').forEach((errorElement) => {
    errorElement.textContent = '';
  });
  elements.employeeForm.querySelectorAll('input, select').forEach((input) => {
    input.setCustomValidity('');
    input.removeAttribute('aria-invalid');
  });
}

function displayFieldErrors(fieldErrors = {}) {
  Object.entries(fieldErrors).forEach(([fieldName, message]) => {
    const input = elements.employeeForm.elements.namedItem(fieldName);
    const errorElement = elements.employeeForm.querySelector(`[data-error-for="${fieldName}"]`);
    if (input instanceof HTMLElement) {
      input.setAttribute('aria-invalid', 'true');
    }
    if (errorElement) {
      errorElement.textContent = message;
    }
  });
}

function todayAsDateInputValue() {
  const today = new Date();
  today.setMinutes(today.getMinutes() - today.getTimezoneOffset());
  return today.toISOString().slice(0, 10);
}

function openEmployeeForm(employee = null) {
  clearNotification();
  clearFieldErrors();
  elements.employeeForm.reset();
  elements.employeeForm.elements.dateOfJoining.max = todayAsDateInputValue();
  state.editingId = employee ? employee.id : null;
  elements.formHeading.textContent = employee ? 'Edit employee' : 'Add an employee';
  elements.saveButton.textContent = employee ? 'Save changes' : 'Save employee';

  if (employee) {
    Object.keys(employee).forEach((fieldName) => {
      const field = elements.employeeForm.elements.namedItem(fieldName);
      if (field && fieldName !== 'id' && fieldName !== 'createdAt' && fieldName !== 'updatedAt') {
        field.value = employee[fieldName] === null ? '' : employee[fieldName];
      }
    });
  }

  elements.formPanel.hidden = false;
  elements.formPanel.scrollIntoView({ behavior: 'smooth', block: 'start' });
  elements.employeeForm.elements.firstName.focus({ preventScroll: true });
}

function closeEmployeeForm() {
  elements.formPanel.hidden = true;
  elements.employeeForm.reset();
  clearFieldErrors();
  state.editingId = null;
}

async function getEmployee(id) {
  const result = await apiRequest(`/${encodeURIComponent(id)}`);
  if (!result || !result.data || typeof result.data.id !== 'number') {
    throw new Error('The employee API returned an invalid employee record.');
  }
  return result.data;
}

function addDetailRow(list, label, value) {
  const term = document.createElement('dt');
  term.textContent = label;
  const description = document.createElement('dd');
  description.textContent = value === null || value === undefined || value === '' ? '—' : String(value);
  list.append(term, description);
}

async function viewEmployee(id) {
  const employee = await getEmployee(id);
  elements.detailsContent.replaceChildren();

  const details = document.createElement('dl');
  details.className = 'details-list';
  addDetailRow(details, 'Employee ID', employee.id);
  addDetailRow(details, 'Name', formatName(employee));
  addDetailRow(details, 'Email', employee.email);
  addDetailRow(details, 'Phone', employee.phoneNumber);
  addDetailRow(details, 'Department', employee.department);
  addDetailRow(details, 'Job title', employee.jobTitle);
  addDetailRow(details, 'Salary', employee.salary);
  addDetailRow(details, 'Date of joining', employee.dateOfJoining);
  addDetailRow(details, 'Status', employee.status);
  addDetailRow(details, 'Created', employee.createdAt);
  addDetailRow(details, 'Last updated', employee.updatedAt);
  elements.detailsContent.append(details);
  elements.detailsDialog.showModal();
}

async function editEmployee(id) {
  showNotification('Loading employee details...', 'info');
  const employee = await getEmployee(id);
  clearNotification();
  openEmployeeForm(employee);
}

async function deleteEmployee(id, button) {
  const employeeName = button.closest('tr').querySelector('.employee-identity strong').textContent;
  if (!window.confirm(`Delete ${employeeName}? This action cannot be undone.`)) {
    return;
  }

  button.disabled = true;
  try {
    const result = await apiRequest(`/${encodeURIComponent(id)}`, { method: 'DELETE' });
    markDashboardDirty();
    const refreshed = await loadEmployees(state.currentPage);
    if (refreshed) {
      showNotification(result && result.message ? result.message : 'Employee deleted successfully.');
    }
  } catch (error) {
    showNotification(error.message, 'error');
  } finally {
    button.disabled = false;
  }
}

function validateForm() {
  clearFieldErrors();
  const requiredNames = [
    'firstName', 'lastName', 'email', 'phoneNumber',
    'department', 'jobTitle', 'salary'
  ];

  requiredNames.forEach((fieldName) => {
    const field = elements.employeeForm.elements.namedItem(fieldName);
    if (!field.value.trim()) {
      field.setCustomValidity('This field is required.');
    }
  });

  elements.employeeForm.elements.email.value = elements.employeeForm.elements.email.value.trim();
  const phone = elements.employeeForm.elements.phoneNumber;
  if (phone.value && !/^[0-9+()\-\s]{7,20}$/.test(phone.value)) {
    phone.setCustomValidity('Enter 7–20 characters using digits, +, -, whitespace, or parentheses.');
  }

  const dateOfJoining = elements.employeeForm.elements.dateOfJoining;
  if (dateOfJoining.value && dateOfJoining.value > todayAsDateInputValue()) {
    dateOfJoining.setCustomValidity('Date of joining cannot be in the future.');
  }

  if (!elements.employeeForm.checkValidity()) {
    elements.employeeForm.reportValidity();
    showNotification('Please correct the highlighted form fields.', 'error');
    return false;
  }
  return true;
}

function buildEmployeePayload() {
  const formData = new FormData(elements.employeeForm);
  const payload = {
    firstName: formData.get('firstName').trim(),
    lastName: formData.get('lastName').trim(),
    email: formData.get('email').trim(),
    phoneNumber: formData.get('phoneNumber').trim(),
    department: formData.get('department').trim(),
    jobTitle: formData.get('jobTitle').trim(),
    salary: Number(formData.get('salary'))
  };
  const dateOfJoining = formData.get('dateOfJoining');
  const status = formData.get('status');

  if (dateOfJoining) {
    payload.dateOfJoining = dateOfJoining;
  }
  if (status) {
    payload.status = status;
  }
  return payload;
}

async function saveEmployee(event) {
  event.preventDefault();
  clearNotification();
  if (!validateForm()) {
    return;
  }

  const isEditing = state.editingId !== null;
  const method = isEditing ? 'PUT' : 'POST';
  const path = isEditing ? `/${encodeURIComponent(state.editingId)}` : '';
  elements.saveButton.disabled = true;

  try {
    const result = await apiRequest(path, {
      method,
      body: buildEmployeePayload()
    });
    markDashboardDirty();
    closeEmployeeForm();
    const refreshed = await loadEmployees(0);
    if (refreshed) {
      showNotification(result && result.message
        ? result.message
        : isEditing ? 'Employee updated successfully.' : 'Employee created successfully.');
    }
  } catch (error) {
    if (error instanceof ApiError) {
      displayFieldErrors(error.fieldErrors);
    }
    showNotification(error.message, 'error');
  } finally {
    elements.saveButton.disabled = false;
  }
}

elements.addButton.addEventListener('click', () => openEmployeeForm());
elements.cancelFormButton.addEventListener('click', closeEmployeeForm);
elements.employeeForm.addEventListener('submit', saveEmployee);
elements.employeeList.addEventListener('click', async (event) => {
  const button = event.target.closest('[data-action]');
  if (!button || button.disabled) {
    return;
  }

  const id = button.dataset.employeeId;
  button.disabled = true;
  try {
    if (button.dataset.action === 'view') {
      await viewEmployee(id);
    } else if (button.dataset.action === 'edit') {
      await editEmployee(id);
    } else if (button.dataset.action === 'delete') {
      await deleteEmployee(id, button);
    }
  } catch (error) {
    showNotification(error.message, 'error');
  } finally {
    button.disabled = false;
  }
});
elements.search.addEventListener('input', () => {
  window.clearTimeout(state.searchTimer);
  state.searchTimer = window.setTimeout(() => loadEmployees(0), 350);
});
elements.filterForm.addEventListener('submit', applyFilters);
elements.filterClearButton.addEventListener('click', clearFilters);

function handleFilterFieldChange(event) {
  if (event.target instanceof HTMLInputElement || event.target instanceof HTMLSelectElement) {
    clearFilterFieldError(event.target);
  }
}
elements.filterForm.addEventListener('input', handleFilterFieldChange);
elements.filterForm.addEventListener('change', handleFilterFieldChange);

elements.previousPageButton.addEventListener('click', () => {
  if (state.currentPage > 0) {
    loadEmployees(state.currentPage - 1);
  }
});
elements.nextPageButton.addEventListener('click', () => {
  if (state.currentPage + 1 < state.totalPages) {
    loadEmployees(state.currentPage + 1);
  }
});
elements.detailsDialog.querySelector('[data-close-dialog]').addEventListener('click', () => {
  elements.detailsDialog.close();
});

window.addEventListener('hashchange', renderCurrentRoute);
renderCurrentRoute();
