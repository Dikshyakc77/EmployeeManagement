package com.example.employeemanagement.controller;

import com.example.employeemanagement.repository.EmployeeRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class EmployeeControllerIntegrationTest {

    private static final String BASE_URL = "/api/v1/employees";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private EmployeeRepository employeeRepository;

    @BeforeEach
    void cleanDatabase() {
        employeeRepository.deleteAll();
    }

    @Test
    void createEmployee_returnsCreatedEmployee() throws Exception {
        mockMvc.perform(post(BASE_URL)
                        .contentType(APPLICATION_JSON)
                        .content(employeeJson("Jane", "Doe", "Jane.Doe@Example.com")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").isNumber())
                .andExpect(jsonPath("$.data.firstName").value("Jane"))
                .andExpect(jsonPath("$.data.email").value("jane.doe@example.com"))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"))
                .andExpect(jsonPath("$.timestamp").exists());

        assertThat(employeeRepository.count()).isEqualTo(1);
    }

    @Test
    void createEmployee_withDuplicateEmail_returnsConflict() throws Exception {
        createEmployee("Jane", "Doe", "jane.doe@example.com");

        mockMvc.perform(post(BASE_URL)
                        .contentType(APPLICATION_JSON)
                        .content(employeeJson("Other", "Person", "JANE.DOE@example.com")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.success").doesNotExist())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message").value("An employee with email 'jane.doe@example.com' already exists"));
    }

    @Test
    void createEmployee_withInvalidRequest_returnsValidationErrors() throws Exception {
        String invalidRequest = "{"
                + "\"firstName\": \"\","
                + "\"lastName\": \"Doe\","
                + "\"email\": \"not-an-email\","
                + "\"phoneNumber\": \"abc\","
                + "\"department\": \"Engineering\","
                + "\"jobTitle\": \"Developer\","
                + "\"salary\": -10,"
                + "\"dateOfJoining\": \"2035-01-01\""
                + "}";

        mockMvc.perform(post(BASE_URL)
                        .contentType(APPLICATION_JSON)
                        .content(invalidRequest))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Validation failed"))
                .andExpect(jsonPath("$.fieldErrors.firstName").exists())
                .andExpect(jsonPath("$.fieldErrors.email").exists())
                .andExpect(jsonPath("$.fieldErrors.phoneNumber").exists())
                .andExpect(jsonPath("$.fieldErrors.salary").exists())
                .andExpect(jsonPath("$.fieldErrors.dateOfJoining").exists())
                .andExpect(jsonPath("$.fieldErrors.status").doesNotExist());
    }

    @Test
    void getEmployeeById_returnsEmployee() throws Exception {
        long id = createEmployee("Jane", "Doe", "jane.doe@example.com");

        mockMvc.perform(get(BASE_URL + "/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(id))
                .andExpect(jsonPath("$.data.email").value("jane.doe@example.com"));
    }

    @Test
    void getEmployeeById_whenMissing_returnsNotFound() throws Exception {
        mockMvc.perform(get(BASE_URL + "/{id}", 9999))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Employee not found with id: 9999"));
    }

    @Test
    void getAllEmployees_supportsPaginationAndSorting() throws Exception {
        createEmployee("Charlie", "Brown", "charlie@example.com");
        createEmployee("Alice", "Smith", "alice@example.com");
        createEmployee("Bob", "Jones", "bob@example.com");

        mockMvc.perform(get(BASE_URL)
                        .param("page", "0")
                        .param("size", "2")
                        .param("sort", "firstName,asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content.length()").value(2))
                .andExpect(jsonPath("$.data.totalElements").value(3))
                .andExpect(jsonPath("$.data.totalPages").value(2))
                .andExpect(jsonPath("$.data.page").value(0))
                .andExpect(jsonPath("$.data.first").value(true))
                .andExpect(jsonPath("$.data.last").value(false))
                .andExpect(jsonPath("$.data.content[0].firstName").value("Alice"));
    }

    @Test
    void getEmployeeStatistics_returnsAggregatedCounts() throws Exception {
        createEmployee("Jane", "Doe", "jane@example.com");
        createEmployee("John", "Smith", "john@example.com");
        createEmployee("Alex", "Brown", "alex@example.com", "INACTIVE");
        createEmployee("Sam", "Taylor", "sam@example.com", "ON_LEAVE");

        mockMvc.perform(get(BASE_URL + "/statistics"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.totalEmployees").value(4))
                .andExpect(jsonPath("$.data.activeEmployees").value(2))
                .andExpect(jsonPath("$.data.inactiveEmployees").value(1))
                .andExpect(jsonPath("$.data.employeesOnLeave").value(1));
    }

    @Test
    void getEmployeeStatistics_whenNoEmployees_returnsZeroCounts() throws Exception {
        mockMvc.perform(get(BASE_URL + "/statistics"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalEmployees").value(0))
                .andExpect(jsonPath("$.data.activeEmployees").value(0))
                .andExpect(jsonPath("$.data.inactiveEmployees").value(0))
                .andExpect(jsonPath("$.data.employeesOnLeave").value(0));
    }

    @Test
    void getAllEmployees_withInvalidSortField_returnsBadRequest() throws Exception {
        mockMvc.perform(get(BASE_URL).param("sort", "password"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("Invalid sort field 'password'")));
    }

    @Test
    void searchEmployees_byNameOrEmail_returnsMatches() throws Exception {
        createEmployee("Jane", "Doe", "jane.doe@example.com");
        createEmployee("John", "Smith", "john.smith@example.com");

        mockMvc.perform(get(BASE_URL + "/search").param("keyword", "jane"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[0].email").value("jane.doe@example.com"));

        mockMvc.perform(get(BASE_URL + "/search").param("keyword", "smith@example"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[0].email").value("john.smith@example.com"));
    }

    @Test
    void searchEmployees_withBlankKeyword_returnsBadRequest() throws Exception {
        mockMvc.perform(get(BASE_URL + "/search").param("keyword", " "))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void getAllEmployees_filtersByDepartment_caseInsensitivePartialMatch() throws Exception {
        createEmployee("Jane", "Doe", "jane@example.com", "ACTIVE", "Engineering", "Developer", "85000.00", "2025-01-15");
        createEmployee("John", "Smith", "john@example.com", "ACTIVE", "Sales", "Manager", "90000.00", "2024-06-01");

        mockMvc.perform(get(BASE_URL).param("department", "engin"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[0].email").value("jane@example.com"));
    }

    @Test
    void getAllEmployees_departmentFilter_doesNotMatchJobTitle() throws Exception {
        // department is IT, jobTitle contains "UI" - must NOT match department=ui
        createEmployee("UI", "Person", "uiux@example.com", "ACTIVE", "IT", "UI/UX", "70000.00", "2025-01-15");
        createEmployee("Real", "UiDept", "uidept@example.com", "ACTIVE", "UI", "Developer", "70000.00", "2025-01-15");

        mockMvc.perform(get(BASE_URL).param("department", "ui"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[0].email").value("uidept@example.com"))
                .andExpect(jsonPath("$.data.content[0].department").value("UI"));
    }

    @Test
    void getAllEmployees_departmentFilter_returnsEmployeesWhoseDepartmentContainsIT() throws Exception {
        createEmployee("Jane", "Doe", "jane@example.com", "ACTIVE", "IT", "Developer", "70000.00", "2025-01-15");
        createEmployee("John", "Smith", "john@example.com", "ACTIVE", "Sales", "Developer", "70000.00", "2025-01-15");

        mockMvc.perform(get(BASE_URL).param("department", "it"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[0].email").value("jane@example.com"))
                .andExpect(jsonPath("$.data.content[0].department").value("IT"));
    }

    @Test
    void getAllEmployees_filtersByJobTitle_caseInsensitivePartialMatch() throws Exception {
        createEmployee("Jane", "Doe", "jane@example.com", "ACTIVE", "Engineering", "Senior Developer", "85000.00", "2025-01-15");
        createEmployee("John", "Smith", "john@example.com", "ACTIVE", "Engineering", "QA Analyst", "70000.00", "2024-06-01");

        mockMvc.perform(get(BASE_URL).param("jobTitle", "developer"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[0].email").value("jane@example.com"));
    }

    @Test
    void getAllEmployees_jobTitleFilter_returnsEmployeesWhoseJobTitleContainsUI() throws Exception {
        createEmployee("Jane", "Doe", "jane@example.com", "ACTIVE", "IT", "UI/UX", "70000.00", "2025-01-15");
        createEmployee("John", "Smith", "john@example.com", "ACTIVE", "IT", "Developer", "70000.00", "2025-01-15");

        mockMvc.perform(get(BASE_URL).param("jobTitle", "ui"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[0].email").value("jane@example.com"))
                .andExpect(jsonPath("$.data.content[0].jobTitle").value("UI/UX"));
    }

    @Test
    void getAllEmployees_jobTitleFilter_returnsEmptyWhenNoMatch() throws Exception {
        createEmployee("Jane", "Doe", "jane@example.com", "ACTIVE", "IT", "UI/UX", "70000.00", "2025-01-15");

        mockMvc.perform(get(BASE_URL).param("jobTitle", "developer"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content.length()").value(0))
                .andExpect(jsonPath("$.data.totalElements").value(0));
    }

    @Test
    void getAllEmployees_filtersByStatus_exactMatch() throws Exception {
        createEmployee("Jane", "Doe", "jane@example.com", "ACTIVE", "Engineering", "Developer", "85000.00", "2025-01-15");
        createEmployee("John", "Smith", "john@example.com", "INACTIVE", "Engineering", "Developer", "85000.00", "2025-01-15");

        mockMvc.perform(get(BASE_URL).param("status", "ACTIVE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[0].status").value("ACTIVE"));
    }

    @Test
    void getAllEmployees_filtersBySalaryRange_inclusive() throws Exception {
        createEmployee("Low", "Pay", "low@example.com", "ACTIVE", "Engineering", "Developer", "50000.00", "2025-01-15");
        createEmployee("Mid", "Pay", "mid@example.com", "ACTIVE", "Engineering", "Developer", "70000.00", "2025-01-15");
        createEmployee("High", "Pay", "high@example.com", "ACTIVE", "Engineering", "Developer", "90000.00", "2025-01-15");

        mockMvc.perform(get(BASE_URL)
                        .param("minSalary", "50000.00")
                        .param("maxSalary", "70000.00"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(2))
                .andExpect(jsonPath("$.data.content[?(@.email=='low@example.com')]").exists())
                .andExpect(jsonPath("$.data.content[?(@.email=='mid@example.com')]").exists());
    }

    @Test
    void getAllEmployees_filtersByDateRange_inclusive() throws Exception {
        createEmployee("Early", "Bird", "early@example.com", "ACTIVE", "Engineering", "Developer", "70000.00", "2024-01-01");
        createEmployee("Middle", "Person", "middle@example.com", "ACTIVE", "Engineering", "Developer", "70000.00", "2024-06-15");
        createEmployee("Late", "Joiner", "late@example.com", "ACTIVE", "Engineering", "Developer", "70000.00", "2025-01-01");

        mockMvc.perform(get(BASE_URL)
                        .param("startDate", "2024-01-01")
                        .param("endDate", "2024-06-15"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(2))
                .andExpect(jsonPath("$.data.content[?(@.email=='early@example.com')]").exists())
                .andExpect(jsonPath("$.data.content[?(@.email=='middle@example.com')]").exists());
    }

    @Test
    void getAllEmployees_combinesMultipleFilters_withAndLogic() throws Exception {
        createEmployee("Jane", "Doe", "jane@example.com", "ACTIVE", "Engineering", "Developer", "85000.00", "2025-01-15");
        createEmployee("John", "Smith", "john@example.com", "ACTIVE", "Engineering", "Manager", "120000.00", "2024-01-10");
        createEmployee("Jill", "Jones", "jill@example.com", "INACTIVE", "Engineering", "Developer", "80000.00", "2025-02-01");

        mockMvc.perform(get(BASE_URL)
                        .param("department", "Engineering")
                        .param("jobTitle", "Developer")
                        .param("status", "ACTIVE")
                        .param("minSalary", "80000.00")
                        .param("maxSalary", "90000.00")
                        .param("startDate", "2025-01-01")
                        .param("endDate", "2025-12-31"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[0].email").value("jane@example.com"));
    }

    @Test
    void getAllEmployees_departmentAndJobTitleFilters_workTogetherUsingAndLogic() throws Exception {
        // Mirrors reported case: IT+UI/UX should match only when BOTH department=IT and jobTitle=UI
        createEmployee("A", "One", "a@example.com", "ACTIVE", "IT", "UI/UX", "70000.00", "2025-01-15");
        createEmployee("B", "Two", "b@example.com", "ACTIVE", "IT", "Developer", "70000.00", "2025-01-15");
        createEmployee("C", "Three", "c@example.com", "ACTIVE", "Design", "UI/UX", "70000.00", "2025-01-15");

        mockMvc.perform(get(BASE_URL).param("department", "it").param("jobTitle", "ui"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[0].email").value("a@example.com"))
                .andExpect(jsonPath("$.data.content[0].department").value("IT"))
                .andExpect(jsonPath("$.data.content[0].jobTitle").value("UI/UX"));
    }

    @Test
    void getAllEmployees_keywordCombinedWithFilters() throws Exception {
        createEmployee("Jane", "Doe", "jane@example.com", "ACTIVE", "Engineering", "Developer", "85000.00", "2025-01-15");
        createEmployee("Jane", "Roe", "jane.roe@example.com", "ACTIVE", "Sales", "Developer", "85000.00", "2025-01-15");
        createEmployee("John", "Smith", "john@example.com", "ACTIVE", "Engineering", "Developer", "85000.00", "2025-01-15");

        mockMvc.perform(get(BASE_URL)
                        .param("keyword", "jane")
                        .param("department", "Engineering"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[0].email").value("jane@example.com"));
    }

    @Test
    void getAllEmployees_withNoMatches_returnsEmptyPage() throws Exception {
        createEmployee("Jane", "Doe", "jane@example.com", "ACTIVE", "Engineering", "Developer", "85000.00", "2025-01-15");

        mockMvc.perform(get(BASE_URL).param("department", "Nonexistent"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content.length()").value(0))
                .andExpect(jsonPath("$.data.totalElements").value(0));
    }

    @Test
    void getAllEmployees_withInvalidStatus_returnsBadRequest() throws Exception {
        mockMvc.perform(get(BASE_URL).param("status", "NOT_A_STATUS"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("Invalid value for parameter 'status'")));
    }

    @Test
    void getAllEmployees_withInvalidDate_returnsBadRequest() throws Exception {
        mockMvc.perform(get(BASE_URL).param("startDate", "2025/01/01"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("Invalid value for parameter 'startDate'")));
    }

    @Test
    void getAllEmployees_withInvalidSalary_returnsBadRequest() throws Exception {
        mockMvc.perform(get(BASE_URL).param("minSalary", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("Invalid value for parameter 'minSalary'")));
    }

    @Test
    void getAllEmployees_withReversedSalaryRange_returnsBadRequest() throws Exception {
        mockMvc.perform(get(BASE_URL)
                        .param("minSalary", "90000")
                        .param("maxSalary", "10000"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("minSalary must not exceed maxSalary"));
    }

    @Test
    void getAllEmployees_withReversedDateRange_returnsBadRequest() throws Exception {
        mockMvc.perform(get(BASE_URL)
                        .param("startDate", "2025-12-31")
                        .param("endDate", "2025-01-01"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("startDate must not be after endDate"));
    }

    @Test
    void getAllEmployees_withFilters_supportsPaginationAndSorting() throws Exception {
        createEmployee("Charlie", "Brown", "charlie@example.com", "ACTIVE", "Engineering", "Developer", "70000.00", "2025-01-15");
        createEmployee("Alice", "Smith", "alice@example.com", "ACTIVE", "Engineering", "Developer", "80000.00", "2025-01-15");
        createEmployee("Bob", "Jones", "bob@example.com", "ACTIVE", "Engineering", "Developer", "90000.00", "2025-01-15");

        mockMvc.perform(get(BASE_URL)
                        .param("department", "Engineering")
                        .param("page", "0")
                        .param("size", "2")
                        .param("sort", "firstName,asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content.length()").value(2))
                .andExpect(jsonPath("$.data.totalElements").value(3))
                .andExpect(jsonPath("$.data.totalPages").value(2))
                .andExpect(jsonPath("$.data.page").value(0))
                .andExpect(jsonPath("$.data.content[0].firstName").value("Alice"));
    }

    @Test
    void getAllEmployees_withEmptyOptionalFilters_behavesLikeUnfilteredListing() throws Exception {
        createEmployee("Jane", "Doe", "jane@example.com");
        createEmployee("John", "Smith", "john@example.com");

        mockMvc.perform(get(BASE_URL)
                        .param("keyword", " ")
                        .param("department", "")
                        .param("jobTitle", "  ")
                        .param("status", "")
                        .param("minSalary", "")
                        .param("maxSalary", " ")
                        .param("startDate", "")
                        .param("endDate", " "))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(2));
    }

    @Test
    void updateEmployee_returnsUpdatedEmployee() throws Exception {
        long id = createEmployee("Jane", "Doe", "jane.doe@example.com");

        mockMvc.perform(put(BASE_URL + "/{id}", id)
                        .contentType(APPLICATION_JSON)
                        .content(employeeJson("Janet", "Doe", "janet.doe@example.com")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(id))
                .andExpect(jsonPath("$.data.firstName").value("Janet"))
                .andExpect(jsonPath("$.data.email").value("janet.doe@example.com"))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"));
    }

    @Test
    void updateEmployee_withDuplicateEmail_returnsConflict() throws Exception {
        createEmployee("Jane", "Doe", "jane.doe@example.com");
        long id = createEmployee("John", "Smith", "john.smith@example.com");

        mockMvc.perform(put(BASE_URL + "/{id}", id)
                        .contentType(APPLICATION_JSON)
                        .content(employeeJson("John", "Smith", "jane.doe@example.com")))
                .andExpect(status().isConflict());
    }

    @Test
    void deleteEmployee_removesEmployee() throws Exception {
        long id = createEmployee("Jane", "Doe", "jane.doe@example.com");

        mockMvc.perform(delete(BASE_URL + "/{id}", id))
                .andExpect(status().isNoContent());

        assertThat(employeeRepository.existsById(id)).isFalse();

        mockMvc.perform(get(BASE_URL + "/{id}", id))
                .andExpect(status().isNotFound());
    }

    @Test
    void getEmployeeById_withNonPositiveId_returnsBadRequest() throws Exception {
        mockMvc.perform(get(BASE_URL + "/{id}", 0))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.id").exists());
    }

    private long createEmployee(String firstName, String lastName, String email) throws Exception {
        return createEmployee(firstName, lastName, email, null);
    }

    private long createEmployee(String firstName, String lastName, String email, String status) throws Exception {
        return createEmployee(firstName, lastName, email, status, "Engineering", "Developer", "85000.00", "2025-01-15");
    }

    private long createEmployee(String firstName, String lastName, String email, String status,
                                String department, String jobTitle, String salary, String dateOfJoining) throws Exception {
        MvcResult result = mockMvc.perform(post(BASE_URL)
                        .contentType(APPLICATION_JSON)
                        .content(employeeJson(firstName, lastName, email, status, department, jobTitle, salary, dateOfJoining)))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
        return body.path("data").path("id").asLong();
    }

    private String employeeJson(String firstName, String lastName, String email) {
        return employeeJson(firstName, lastName, email, null);
    }

    private String employeeJson(String firstName, String lastName, String email, String status) {
        return employeeJson(firstName, lastName, email, status, "Engineering", "Developer", "85000.00", "2025-01-15");
    }

    private String employeeJson(String firstName, String lastName, String email, String status,
                                String department, String jobTitle, String salary, String dateOfJoining) {
        return "{"
                + "\"firstName\": \"" + firstName + "\","
                + "\"lastName\": \"" + lastName + "\","
                + "\"email\": \"" + email + "\","
                + (status == null ? "" : "\"status\": \"" + status + "\",")
                + "\"phoneNumber\": \"+1-555-0100\","
                + "\"department\": \"" + department + "\","
                + "\"jobTitle\": \"" + jobTitle + "\","
                + "\"salary\": " + salary + ","
                + "\"dateOfJoining\": \"" + dateOfJoining + "\""
                + "}";
    }
}
