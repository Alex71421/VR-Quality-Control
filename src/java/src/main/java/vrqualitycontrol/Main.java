package vrqualitycontrol;

import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;

public class Main {
    public static void main(String[] args) {
        System.setOut(new PrintStream(System.out, true, StandardCharsets.UTF_8));
        String command = args.length == 0 ? "demo" : args[0];

        try {
            DatabaseRepository repository = new DatabaseRepository(DatabaseConfig.fromEnv());
            QualityControl control = repository.load();

            switch (command) {
                case "demo":
                    runDemo(control);
                    break;
                case "register":
                    if (args.length < 4) {
                        System.out.println("Использование: register <serial> <modelId> <batch>");
                        return;
                    }
                    if (control.registerHelmet(args[1], Integer.parseInt(args[2]), args[3])) {
                        System.out.println("Шлем " + args[1] + " зарегистрирован.");
                    }
                    break;
                case "create-act":
                    if (args.length < 4) {
                        System.out.println("Использование: create-act <serial> <YYYY-MM-DD> <inspectorName>");
                        return;
                    }
                    ControlAct created = control.createAct(args[1], args[2], args[3]);
                    System.out.println("Создан акт " + created.getActId());
                    break;
                case "add-result":
                    if (args.length < 4) {
                        System.out.println("Использование: add-result <actId> <itemId> <true|false> [defect]");
                        return;
                    }
                    ControlAct targetAct = control.getAct(Integer.parseInt(args[1]));
                    CheckItem item = control.getCheckItem(Integer.parseInt(args[2]));
                    if (targetAct == null || item == null) {
                        System.out.println("Акт или пункт проверки не найден.");
                        return;
                    }
                    boolean passed = Boolean.parseBoolean(args[3]);
                    String defect = args.length >= 5 ? args[4] : "";
                    if (control.addResult(targetAct, item, passed, defect)) {
                        System.out.println("Результат записан.");
                    }
                    break;
                case "close-act":
                    if (args.length < 2) {
                        System.out.println("Использование: close-act <actId>");
                        return;
                    }
                    ControlAct actToClose = control.getAct(Integer.parseInt(args[1]));
                    if (actToClose == null) {
                        System.out.println("Акт не найден.");
                        return;
                    }
                    String decision = control.closeAct(actToClose);
                    if (decision == null) {
                        System.out.println("Нельзя закрыть акт: заполнены не все пункты проверки модели.");
                    } else {
                        System.out.println("Акт " + actToClose.getActId() + " закрыт. Решение: " + decision);
                    }
                    break;
                case "protocol":
                    if (args.length < 2) {
                        System.out.println("Использование: protocol <actId>");
                        return;
                    }
                    ControlAct actToPrint = control.getAct(Integer.parseInt(args[1]));
                    if (actToPrint == null) {
                        System.out.println("Акт не найден.");
                        return;
                    }
                    Report protocol = new InspectionProtocol(actToPrint);
                    protocol.print();
                    break;
                case "defects":
                    if (args.length < 3) {
                        System.out.println("Использование: defects <dateFrom> <dateTo>");
                        return;
                    }
                    Report defects = new DefectReport(control.getModels(), control.getActs(), args[1], args[2]);
                    defects.print();
                    break;
                default:
                    System.out.println("Неизвестная команда: " + command);
            }
        } catch (SQLException | IllegalArgumentException | IllegalStateException e) {
            System.out.println("Ошибка: " + e.getMessage());
        }
    }

    private static void runDemo(QualityControl control) throws SQLException {
        control.registerHelmet("VR1-0003", 1, "P-12");
        ControlAct act = control.createAct("VR1-0003", "2026-10-25", "Петров И. С.");
        control.addResult(act, control.getCheckItem(1), true, "");
        control.addResult(act, control.getCheckItem(2), true, "");
        control.addResult(act, control.getCheckItem(3), true, "");
        control.addResult(act, control.getCheckItem(4), false, "Нечёткость изображения по краям");
        control.closeAct(act);

        Report protocol = new InspectionProtocol(act);
        protocol.print();

        System.out.println();
        Report defects = new DefectReport(control.getModels(), control.getActs(), "2026-10-20", "2026-10-31");
        defects.print();
    }
}