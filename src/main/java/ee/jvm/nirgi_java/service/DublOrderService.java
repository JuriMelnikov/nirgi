package ee.jvm.nirgi_java.service;

import ee.jvm.nirgi_java.classes.DublOrder;
import ee.jvm.nirgi_java.classes.Model;
import ee.jvm.nirgi_java.classes.Order;
import ee.jvm.nirgi_java.repository.DublOrderRepository;
import ee.jvm.nirgi_java.repository.ModelListRepository;
import ee.jvm.nirgi_java.repository.OrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
@Transactional
public class DublOrderService {

    private final DublOrderRepository dublOrderRepository;
    private final OrderRepository orderRepository;
    private final ModelListRepository modelListRepository;

    public DublOrderService(DublOrderRepository dublOrderRepository,
                            OrderRepository orderRepository,
                            ModelListRepository modelListRepository) {
        this.dublOrderRepository = dublOrderRepository;
        this.orderRepository = orderRepository;
        this.modelListRepository = modelListRepository;
    }

    public List<DublOrder> getAllDublOrders() {
        return dublOrderRepository.findAll();
    }

    public Optional<DublOrder> getDublOrderById(Long id) {
        return dublOrderRepository.findById(id);
    }

    public List<DublOrder> getDublOrdersByTargetWeek(Integer year, Integer month, Integer week) {
        return dublOrderRepository.findByTargetYearAndTargetMonthAndTargetWeek(year, month, week);
    }

    public List<DublOrder> getDublOrdersByOriginalWeek(Integer year, Integer month, Integer week) {
        return dublOrderRepository.findByOriginalYearAndOriginalMonthAndOriginalWeek(year, month, week);
    }

    public List<DublOrder> getDublOrdersByOrderId(Long orderId) {
        return dublOrderRepository.findByOrderId(orderId);
    }

    /**
     * Создает упрощенную запись переноса заказа для модального окна переноса.
     * Сохраняются только ссылка на оригинальный заказ и целевая неделя/месяц/год.
     * Остальные поля (original-поля заполняются из оригинального заказа,
     * DublModels не создаются).
     *
     * @param orderId      ID оригинального заказа
     * @param targetYear   целевой год переноса
     * @param targetMonth  целевой месяц переноса
     * @param targetWeek   целевая неделя переноса
     * @return созданный DublOrder
     */
    public DublOrder createSimpleDublOrder(Long orderId, Integer targetYear, Integer targetMonth, Integer targetWeek) {
        Order originalOrder = orderRepository.findById(orderId)
                .orElseThrow(() -> new IllegalArgumentException("Order not found with id: " + orderId));

        // Проверяем, не существует ли уже дубликат для этой целевой недели
        Optional<DublOrder> existingDubl = dublOrderRepository
                .findByOrderIdAndTargetYearAndTargetMonthAndTargetWeek(orderId, targetYear, targetMonth, targetWeek);

        if (existingDubl.isPresent()) {
            throw new IllegalStateException("DublOrder already exists for this order and target week");
        }

        DublOrder dublOrder = new DublOrder();
        dublOrder.setOrder(originalOrder);
        dublOrder.setOriginalYear(originalOrder.getYear());
        dublOrder.setOriginalMonth(originalOrder.getMonth());
        dublOrder.setOriginalWeek(originalOrder.getWeek());
        dublOrder.setTargetYear(targetYear);
        dublOrder.setTargetMonth(targetMonth);
        dublOrder.setTargetWeek(targetWeek);

        return dublOrderRepository.save(dublOrder);
    }

    /**
     * Создает дубликат ордера для следующей недели с указанием выполненной работы в оригинальной неделе
     * 
     * @param orderId ID оригинального ордера
     * @param completedWork Map где ключ - modelListId, значение - количество выполненной работы в оригинальной неделе
     * @param targetYear Год целевой недели
     * @param targetMonth Месяц целевой недели
     * @param targetWeek Целевая неделя
     * @return Созданный DublOrder
     */
    public DublOrder createDublOrder(Long orderId, Map<Long, Integer> completedWork,
                                      Integer targetYear, Integer targetMonth, Integer targetWeek) {
        Order originalOrder = orderRepository.findById(orderId)
                .orElseThrow(() -> new IllegalArgumentException("Order not found with id: " + orderId));

        // Проверяем, не существует ли уже дубликат для этой целевой недели
        Optional<DublOrder> existingDubl = dublOrderRepository
                .findByOrderIdAndTargetYearAndTargetMonthAndTargetWeek(orderId, targetYear, targetMonth, targetWeek);

        if (existingDubl.isPresent()) {
            throw new IllegalStateException("DublOrder already exists for this order and target week");
        }

        // Проверяем, что выполненная работа не превышает заказанное количество по каждой модели
        for (Model model : originalOrder.getModels()) {
            Long modelListId = model.getModelList().getId();
            Integer totalCount = model.getCount();
            Integer completedInOriginalWeek = completedWork.getOrDefault(modelListId, 0);

            if (totalCount - completedInOriginalWeek < 0) {
                throw new IllegalArgumentException("Completed work cannot exceed total count for model: " + modelListId);
            }
        }

        DublOrder dublOrder = new DublOrder();
        dublOrder.setOrder(originalOrder);
        dublOrder.setOriginalYear(originalOrder.getYear());
        dublOrder.setOriginalMonth(originalOrder.getMonth());
        dublOrder.setOriginalWeek(originalOrder.getWeek());
        dublOrder.setTargetYear(targetYear);
        dublOrder.setTargetMonth(targetMonth);
        dublOrder.setTargetWeek(targetWeek);

        return dublOrderRepository.save(dublOrder);
    }

    public boolean deleteDublOrder(Long id) {
        try {
            dublOrderRepository.deleteById(id);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

}
