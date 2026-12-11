package com.medivault.server;

import com.medivault.controller.ActivityController;
import com.medivault.controller.AlertController;
import com.medivault.controller.AlertSettingsController;
import com.medivault.controller.AnalyticsController;
import com.medivault.controller.AuthController;
import com.medivault.controller.BackupController;
import com.medivault.controller.FamilyController;
import com.medivault.controller.HealthController;
import com.medivault.controller.ImportController;
import com.medivault.controller.MedicineController;
import com.medivault.controller.PurchaseController;
import com.medivault.controller.ReportController;
import com.medivault.repository.ActivityRepository;
import com.medivault.repository.AlertSettingsRepository;
import com.medivault.repository.CsvStore;
import com.medivault.repository.FamilyRepository;
import com.medivault.repository.MedicineRepository;
import com.medivault.repository.RefillRepository;
import com.medivault.repository.UserRepository;
import com.medivault.service.ActivityService;
import com.medivault.service.AlertService;
import com.medivault.service.AlertSettingsService;
import com.medivault.service.AnalyticsService;
import com.medivault.service.AuthService;
import com.medivault.service.BackupService;
import com.medivault.service.FamilyService;
import com.medivault.service.ImportService;
import com.medivault.service.MedicineService;
import com.medivault.service.PurchaseService;
import com.medivault.service.ReportService;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.concurrent.Executors;

/**
 * Configures and wires the Core Java HttpServer, repositories, services, and REST controllers.
 */
public class HttpServerConfig {
    private final HttpServer server;

    public HttpServerConfig(int port, CsvStore store) throws IOException {
        // Repositories
        UserRepository userRepository = new UserRepository(store);
        MedicineRepository medicineRepository = new MedicineRepository(store);
        FamilyRepository familyRepository = new FamilyRepository(store);
        RefillRepository refillRepository = new RefillRepository(store);
        ActivityRepository activityRepository = new ActivityRepository(store);
        AlertSettingsRepository alertSettingsRepository = new AlertSettingsRepository(store);

        // Services
        AuthService authService = new AuthService(userRepository);
        ActivityService activityService = new ActivityService(activityRepository);
        AlertSettingsService alertSettingsService = new AlertSettingsService(alertSettingsRepository);
        MedicineService medicineService = new MedicineService(medicineRepository, familyRepository, refillRepository, activityService);
        FamilyService familyService = new FamilyService(familyRepository, medicineRepository, activityService);
        AlertService alertService = new AlertService(medicineService, alertSettingsService);
        PurchaseService purchaseService = new PurchaseService(refillRepository, medicineRepository, medicineService, activityService);
        ReportService reportService = new ReportService(medicineService, purchaseService);
        AnalyticsService analyticsService = new AnalyticsService(medicineRepository, refillRepository, medicineService);
        ImportService importService = new ImportService(medicineService, medicineRepository, familyRepository);
        BackupService backupService = new BackupService(medicineRepository, familyRepository, refillRepository, medicineService, activityService);

        // Controllers
        AuthController authController = new AuthController(authService);
        MedicineController medicineController = new MedicineController(authService, medicineService);
        FamilyController familyController = new FamilyController(authService, familyService);
        AlertController alertController = new AlertController(authService, alertService);
        ReportController reportController = new ReportController(authService, reportService);
        ActivityController activityController = new ActivityController(authService, activityService);
        ImportController importController = new ImportController(authService, importService);
        BackupController backupController = new BackupController(authService, backupService);
        PurchaseController purchaseController = new PurchaseController(authService, purchaseService);
        AlertSettingsController alertSettingsController = new AlertSettingsController(authService, alertSettingsService);
        AnalyticsController analyticsController = new AnalyticsController(authService, analyticsService);
        HealthController healthController = new HealthController();

        // Bind to 0.0.0.0 so Docker / Render can route external requests
        this.server = HttpServer.create(new InetSocketAddress("0.0.0.0", port), 0);
        this.server.createContext("/api/health", healthController);
        this.server.createContext("/api/auth/", authController);
        this.server.createContext("/api/medicines/import/", importController);
        this.server.createContext("/api/medicines", medicineController);
        this.server.createContext("/api/family", familyController);
        this.server.createContext("/api/alerts/", alertController);
        this.server.createContext("/api/dashboard", alertController);
        this.server.createContext("/api/reports/", reportController);
        this.server.createContext("/api/activities", activityController);
        this.server.createContext("/api/backup/", backupController);
        this.server.createContext("/api/purchases", purchaseController);
        this.server.createContext("/api/settings/alerts", alertSettingsController);
        this.server.createContext("/api/analytics", analyticsController);
        this.server.createContext("/", new StaticFileHandler());
        this.server.setExecutor(Executors.newFixedThreadPool(8));
    }

    public void start() {
        server.start();
    }

    public void stop(int delaySeconds) {
        server.stop(delaySeconds);
    }

    public int getPort() {
        return server.getAddress().getPort();
    }
}
