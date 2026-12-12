import Foundation
import BackgroundTasks
import UserNotifications
import Shared

final class LocalAlertManager {
    static let shared = LocalAlertManager()
    static let refreshTaskIdentifier = "org.fishingconditions.ios.refresh"

    private init() {}

    func registerBackgroundTasks() {
        BGTaskScheduler.shared.register(
            forTaskWithIdentifier: Self.refreshTaskIdentifier,
            using: nil
        ) { task in
            guard let refreshTask = task as? BGAppRefreshTask else {
                task.setTaskCompleted(success: false)
                return
            }
            self.handleAppRefresh(task: refreshTask)
        }
    }

    private func handleAppRefresh(task: BGAppRefreshTask) {
        let workTask = Task {
            do {
                let prefs = try await SharedViewModels.shared.getPreferences()
                self.syncSchedule(preferences: prefs)
                let alerts = try await SharedViewModels.shared.runBackgroundAlertCheck()
                self.postLocalAlerts(alerts)
                task.setTaskCompleted(success: !Task.isCancelled)
            } catch {
                task.setTaskCompleted(success: false)
            }
        }

        task.expirationHandler = {
            workTask.cancel()
        }
    }

    func syncSchedule(preferences: UserPreferences) {
        guard preferences.alertsEnabled else {
            BGTaskScheduler.shared.cancel(taskRequestWithIdentifier: Self.refreshTaskIdentifier)
            return
        }

        let hours = max(1, min(24, Int(preferences.alertCheckIntervalHours)))
        let request = BGAppRefreshTaskRequest(identifier: Self.refreshTaskIdentifier)
        request.earliestBeginDate = Date(timeIntervalSinceNow: Double(hours) * 3600.0)
        try? BGTaskScheduler.shared.submit(request)
    }

    func requestPermission() async -> Bool {
        let center = UNUserNotificationCenter.current()
        do {
            return try await center.requestAuthorization(options: [.alert, .sound, .badge])
        } catch {
            return false
        }
    }

    func postLocalAlerts(_ alerts: [LocalConditionAlert]) {
        guard !alerts.isEmpty else { return }
        let center = UNUserNotificationCenter.current()
        for alert in alerts {
            let content = UNMutableNotificationContent()
            content.title = alert.title
            content.body = alert.body
            content.sound = .default

            let trigger = UNTimeIntervalNotificationTrigger(timeInterval: 1, repeats: false)
            let req = UNNotificationRequest(
                identifier: alert.alertKey,
                content: content,
                trigger: trigger
            )
            center.add(req)
        }
    }
}
