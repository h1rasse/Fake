import SwiftUI
import UserNotifications
import PhotosUI
import UIKit

@main
struct FakeNotifApp: App {
    @UIApplicationDelegateAdaptor(AppDelegate.self) private var appDelegate

    var body: some Scene {
        WindowGroup {
            ContentView()
        }
    }
}

final class AppDelegate: NSObject, UIApplicationDelegate, UNUserNotificationCenterDelegate {
    func application(
        _ application: UIApplication,
        didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey: Any]? = nil
    ) -> Bool {
        let center = UNUserNotificationCenter.current()
        center.delegate = self
        return true
    }

    func userNotificationCenter(
        _ center: UNUserNotificationCenter,
        willPresent notification: UNNotification,
        withCompletionHandler completionHandler: @escaping (UNNotificationPresentationOptions) -> Void
    ) {
        completionHandler([.banner, .sound, .badge])
    }
}

struct ContentView: View {
    @State private var appLabel = "Aplikasi Demo"
    @State private var notificationTitle = "[DEMO] Notifikasi Simulasi"
    @State private var message = "Ini adalah notifikasi lokal untuk pengujian."
    @State private var amount = "2000000"
    @State private var useAmount = true
    @State private var count = "1"
    @State private var delay = "1"
    @State private var selectedPhoto: PhotosPickerItem?
    @State private var selectedImage: UIImage?
    @State private var statusMessage: String?
    @State private var showingPermissionAlert = false

    private let notificationCenter = UNUserNotificationCenter.current()

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    VStack(alignment: .leading, spacing: 8) {
                        Label("Local Notification Demo", systemImage: "bell.badge.fill")
                            .font(.title3.weight(.semibold))
                        Text("Aplikasi ini hanya membuat notifikasi lokal bertanda [DEMO] untuk pengujian.")
                            .font(.footnote)
                            .foregroundStyle(.secondary)
                    }
                    .padding(.vertical, 4)
                }

                Section("Konten demo") {
                    TextField("Label aplikasi", text: $appLabel)
                    TextField("Judul notifikasi", text: $notificationTitle)
                    TextField("Pesan notifikasi", text: $message, axis: .vertical)
                        .lineLimit(2...5)
                }

                Section("Data opsional") {
                    Toggle("Tampilkan nominal simulasi", isOn: $useAmount)
                    if useAmount {
                        TextField("Nominal", text: $amount)
                            .keyboardType(.decimalPad)
                    }
                }

                Section("Jadwal pengiriman") {
                    TextField("Jumlah notifikasi", text: $count)
                        .keyboardType(.numberPad)
                    TextField("Jeda antar-notifikasi (detik)", text: $delay)
                        .keyboardType(.decimalPad)

                    HStack {
                        PhotosPicker(selection: $selectedPhoto, matching: .images) {
                            Label("Pilih gambar", systemImage: "photo")
                        }
                        Spacer()
                        if let selectedImage {
                            Image(uiImage: selectedImage)
                                .resizable()
                                .scaledToFill()
                                .frame(width: 42, height: 42)
                                .clipShape(RoundedRectangle(cornerRadius: 8))
                        }
                    }
                }

                Section {
                    Button {
                        requestPermissionAndSchedule()
                    } label: {
                        Label("Jadwalkan notifikasi DEMO", systemImage: "bell.and.waves.left.and.right.fill")
                            .frame(maxWidth: .infinity)
                    }
                    .buttonStyle(.borderedProminent)

                    Button(role: .destructive) {
                        cancelScheduledNotifications()
                    } label: {
                        Label("Batalkan semua jadwal", systemImage: "bell.slash.fill")
                            .frame(maxWidth: .infinity)
                    }
                }
            }
            .navigationTitle("FakeNotif Demo")
            .task(id: selectedPhoto) {
                guard let selectedPhoto else { return }
                if let data = try? await selectedPhoto.loadTransferable(type: Data.self) {
                    selectedImage = UIImage(data: data)
                }
            }
            .alert("FakeNotif Demo", isPresented: Binding(
                get: { statusMessage != nil },
                set: { if !$0 { statusMessage = nil } }
            )) {
                Button("OK") { statusMessage = nil }
            } message: {
                Text(statusMessage ?? "")
            }
        }
    }

    private func requestPermissionAndSchedule() {
        notificationCenter.requestAuthorization(options: [.alert, .sound, .badge]) { granted, error in
            DispatchQueue.main.async {
                if let error {
                    statusMessage = "Izin notifikasi gagal: \(error.localizedDescription)"
                    return
                }
                guard granted else {
                    showingPermissionAlert = true
                    statusMessage = "Izin notifikasi ditolak. Aktifkan di Settings untuk pengujian."
                    return
                }
                scheduleNotifications()
            }
        }
    }

    private func scheduleNotifications() {
        guard let total = Int(count), (1...20).contains(total) else {
            statusMessage = "Jumlah notifikasi harus antara 1 sampai 20."
            return
        }
        guard let interval = Double(delay), interval >= 0 else {
            statusMessage = "Jeda harus berupa angka nol atau lebih."
            return
        }
        if useAmount && (Double(amount) == nil || Double(amount)! < 0) {
            statusMessage = "Nominal harus berupa angka nol atau lebih."
            return
        }
        guard !notificationTitle.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty else {
            statusMessage = "Judul notifikasi tidak boleh kosong."
            return
        }
        guard !message.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty else {
            statusMessage = "Pesan notifikasi tidak boleh kosong."
            return
        }

        cancelScheduledNotifications(showMessage: false)
        for index in 0..<total {
            let content = UNMutableNotificationContent()
            content.title = notificationTitle.hasPrefix("[DEMO]") ? notificationTitle : "[DEMO] \(notificationTitle)"
            content.subtitle = "Simulasi lokal — \(appLabel)"
            content.body = useAmount ? "\(message) Nominal demo: \(formattedAmount())." : message
            content.sound = .default
            content.badge = NSNumber(value: index + 1)

            let seconds = max(1, interval * Double(index + 1))
            let trigger = UNTimeIntervalNotificationTrigger(timeInterval: seconds, repeats: false)
            let request = UNNotificationRequest(
                identifier: "fake-notif-demo-\(UUID().uuidString)",
                content: content,
                trigger: trigger
            )
            notificationCenter.add(request)
        }
        statusMessage = "\(total) notifikasi DEMO berhasil dijadwalkan."
    }

    private func cancelScheduledNotifications(showMessage: Bool = true) {
        notificationCenter.removeAllPendingNotificationRequests()
        notificationCenter.removeAllDeliveredNotifications()
        if showMessage {
            statusMessage = "Semua notifikasi DEMO dibatalkan."
        }
    }

    private func formattedAmount() -> String {
        guard let value = Double(amount) else { return "0" }
        let formatter = NumberFormatter()
        formatter.locale = Locale(identifier: "id_ID")
        formatter.numberStyle = .currency
        formatter.currencySymbol = "Rp"
        formatter.maximumFractionDigits = 2
        return formatter.string(from: NSNumber(value: value)) ?? "Rp 0"
    }
}
