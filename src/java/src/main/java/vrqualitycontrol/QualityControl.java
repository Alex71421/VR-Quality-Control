package vrqualitycontrol;

import java.sql.SQLException;
import java.util.List;
import java.util.Map;

public class QualityControl {
    private final Map<Integer, HelmetModel> models;
    private final Map<Integer, CheckItem> checkItems;
    private final Map<String, Helmet> helmets;
    private final Map<Integer, Employee> employees;
    private final List<ControlAct> acts;
    private final DatabaseRepository repository;

    public QualityControl(Map<Integer, HelmetModel> models, Map<Integer, CheckItem> checkItems,
                          Map<String, Helmet> helmets, Map<Integer, Employee> employees,
                          List<ControlAct> acts, DatabaseRepository repository) {
        this.models = models;
        this.checkItems = checkItems;
        this.helmets = helmets;
        this.employees = employees;
        this.acts = acts;
        this.repository = repository;
    }

    public boolean registerHelmet(String serial, int modelId, String batch) throws SQLException {
        if (helmets.containsKey(serial)) {
            System.out.println("Шлем " + serial + " уже зарегистрирован");
            return false;
        }
        repository.insertHelmet(serial, modelId, batch);
        HelmetModel model = models.get(modelId);
        helmets.put(serial, new Helmet(serial, model, batch));
        return true;
    }

    public ControlAct createAct(String serial, String date, String inspectorName) throws SQLException {
        int[] ids = repository.createAct(serial, date, inspectorName);
        int actId = ids[0];
        int employeeId = ids[1];

        Employee inspector = employees.get(employeeId);
        if (inspector == null) {
            inspector = new Employee(employeeId, inspectorName);
            employees.put(employeeId, inspector);
        }

        Helmet helmet = helmets.get(serial);
        ControlAct act = new ControlAct(actId, helmet, date, inspector, null);
        acts.add(act);
        return act;
    }

    public boolean addResult(ControlAct act, CheckItem item, boolean passed, String defect) throws SQLException {
        if (!act.addResult(item, passed, defect)) {
            return false;
        }
        repository.insertCheckResult(act.getActId(), item.getItemId(), passed, defect);
        return true;
    }

    public String closeAct(ControlAct act) throws SQLException {
        if (!hasAllModelCheckItems(act)) {
            System.out.println("В акте " + act.getActId() + " заполнены не все пункты проверки модели");
            return null;
        }
        String decision = act.closeAct();
        if (decision == null) {
            return null;
        }
        repository.updateActDecision(act.getActId(), decision);
        return decision;
    }

    private boolean hasAllModelCheckItems(ControlAct act) {
        int modelId = act.getHelmet().getModel().getModelId();
        int requiredCount = 0;
        for (CheckItem item : checkItems.values()) {
            if (item.getModel().getModelId() == modelId) {
                requiredCount++;
            }
        }
        return requiredCount > 0 && act.getResults().size() == requiredCount;
    }

    public ControlAct getAct(int actId) {
        for (ControlAct act : acts) {
            if (act.getActId() == actId) {
                return act;
            }
        }
        return null;
    }

    public CheckItem getCheckItem(int itemId) {
        return checkItems.get(itemId);
    }

    public List<HelmetModel> getModels() {
        return List.copyOf(models.values());
    }

    public List<ControlAct> getActs() {
        return List.copyOf(acts);
    }
}