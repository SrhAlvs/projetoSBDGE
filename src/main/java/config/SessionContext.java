package config;

/*
* Guarda em memória os dados do usuário autenticado
* enquanto o programa estiver rodando
* */
public class SessionContext {

    private static Integer userId;
    private static Integer employeeId;
    private static String username;
    private static String employeeName;
    private static String roleName;

    public static void startSession(int userId, int employeeId, String username, String employeeName, String roleName) {
        SessionContext.userId = userId;
        SessionContext.employeeId = employeeId;
        SessionContext.username = username;
        SessionContext.employeeName = employeeName;
        SessionContext.roleName = roleName;
    }

    public static void clearSession() {
        userId = null;
        employeeId = null;
        username = null;
        employeeName = null;
        roleName = null;
    }

    public static boolean isAuthenticated() {
        return userId != null && roleName != null;
    }

    public static Integer getUserId() {
        return userId;
    }

    public static Integer getEmployeeId() {
        return employeeId;
    }

    public static String getUsername() {
        return username;
    }

    public static String getEmployeeName() {
        return employeeName;
    }

    public static String getRoleName() {
        return roleName;
    }
}