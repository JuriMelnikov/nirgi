package ee.jvm.nirgi_java.controller;

import ee.jvm.nirgi_java.dto.SalaryRecord;
import ee.jvm.nirgi_java.repository.WorkResultRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SalaryControllerTest {

    @Mock
    private WorkResultRepository workResultRepository;

    @InjectMocks
    private SalaryController salaryController;

    @Test
    void getSalaryRecordsReturnsRecordsForSpecifiedMonth() {
        SalaryRecord record1 = new SalaryRecord(1L, "Ivan", "Ivanov", 10.0, 100.0);
        SalaryRecord record2 = new SalaryRecord(2L, "Petr", "Petrov", 20.0, 200.0);

        when(workResultRepository.findSalaryRecordsByMonthAndYear(2026, 3))
                .thenReturn(List.of(record1, record2));

        ResponseEntity<List<SalaryRecord>> response = salaryController.getSalaryRecords(2026, 3);

        assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(response.getBody()).containsExactly(record1, record2);
    }

    @Test
    void getSalaryRecordsReturnsEmptyWhenNoWorkResults() {
        when(workResultRepository.findSalaryRecordsByMonthAndYear(2026, 3))
                .thenReturn(List.of());

        ResponseEntity<List<SalaryRecord>> response = salaryController.getSalaryRecords(2026, 3);

        assertThat(response.getBody()).isEmpty();
    }

    @Test
    void getSalaryRecordsFiltersByYearAndMonth() {
        SalaryRecord marchRecord = new SalaryRecord(1L, "Ivan", "Ivanov", 10.0, 100.0);

        when(workResultRepository.findSalaryRecordsByMonthAndYear(2026, 3))
                .thenReturn(List.of(marchRecord));
        when(workResultRepository.findSalaryRecordsByMonthAndYear(2026, 4))
                .thenReturn(List.of());

        assertThat(salaryController.getSalaryRecords(2026, 3).getBody()).containsExactly(marchRecord);
        assertThat(salaryController.getSalaryRecords(2026, 4).getBody()).isEmpty();
    }

    @Test
    void getSalaryRecordsIncludesWorkResultsForTransferredOrders() {
        // Работа выполнена в марте (целевая неделя переноса), заказ перенесён из февраля.
        // Зарплата должна включать выполненную работу по дате выполнения (год/месяц WorkResult),
        // а не по дате оригинального заказа.
        SalaryRecord transferredOrderRecord = new SalaryRecord(1L, "Ivan", "Ivanov", 15.0, 150.0);

        when(workResultRepository.findSalaryRecordsByMonthAndYear(2026, 3))
                .thenReturn(List.of(transferredOrderRecord));

        ResponseEntity<List<SalaryRecord>> response = salaryController.getSalaryRecords(2026, 3);

        assertThat(response.getBody()).containsExactly(transferredOrderRecord);
        assertThat(response.getBody().get(0).totalEarnings()).isEqualTo(150.0);
        assertThat(response.getBody().get(0).totalTime()).isEqualTo(15.0);
    }
}
