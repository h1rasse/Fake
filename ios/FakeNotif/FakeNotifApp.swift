import SwiftUI
import UserNotifications
import PhotosUI
import UIKit

@main
struct FakeNotifApp: App {
    var body: some Scene {
        WindowGroup {
            ContentView()
        }
    }
}

struct ContentView: View {
    @State private var appName = "Bank Notification Demo"
    @State private var title = "[DEMO] Transfer Masuk"
    @State private var useCustomMessage = false
    @State private var customMessage = ""
    @State private var amount = "2000000.00"
    @State private var randomAmount = false
    @State private var minAmount = ""
    @State private var maxAmount = ""
    @State private var notificationCount = "1"
    @State private var delaySeconds = "1"
    @State private var selectedPhoto: PhotosPickerItem?
    @State private var selectedImageData: Data?
    @State private var isSending = false
    @State private var alertMessage: String?

    private let notificationCenter = UNUserNotificationCenter.current()

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    Text("Bank Notification Demo")
                        .font(.title2.bold())
                    Text("Hanya untuk simulasi/testing. Semua notifikasi diberi label [DEMO].")
                        .font(.footnote)
                        .foregroundStyle(.red)
                }

                Section("Identitas demo") {
                    TextField("Nama aplikasi di header", text: $appName)
                    TextField("Judul notifikasi", text: $title)
                }

                Section("Isi pesan") {
                    Toggle("Gunakan pesan custom demo", isOn: $useCustomMessage)
                    if useCustomMessage {
                        TextField("Pesan custom untuk simulasi", text: $customMessage, axis: .vertical)
                            .lineLimit(3...6)
                    }
                }

                Section("Nominal simulasi (Rp)") {
                    TextField("Nominal", text: $amount)
                        .keyboardType(.decimalPad)
                    Toggle("Randomize nominal", isOn: $randomAmount)
                    if randomAmount {
                        TextField("Minimum", text: $minAmount).keyboardType(.decimalPad)
                        TextField("Maksimum", text: $maxAmount).keyboardType(.decimalPad)
                    }
                }

                Section("Pengiriman") {
                    TextField("Jumlah notifikasi", text: $notificationCount).keyboardType(.numberPad)
                    TextField("Jeda antar-notifikasi (detik)", text: $delaySeconds).keyboardType(.decimalPad)
                    HStack {
                        PhotosPicker(selection: $selectedPhoto, matching: .images) {
                            Label("Pilih Ikon dari Galeri", systemImage: "photo")
                        }
                        Spacer()
                        if let selectedImageData, let image = UIImage(data: selectedImageData) {
                            Image(uiImage: image)
                                .resizable()
                                .scaledToFill()
                                .frame(width: 44, height: 44)
                                .clipShape(RoundedRectangle(cornerRadius: 8))
                        }
                    }
                    Button("Kirim Notifikasi DEMO") {
                        sendNotifications()
                    }
                    .buttonStyle(.borderedProminent)
                    .disabled(isSending)

                    Button("Hentikan Pengiriman", role: .destructive) {
                        stopNotifications()
                    }
                    .disabled(!isSending)
                }
            }
            .navigationTitle("FakeNotif")
            .task(id: selectedPhoto) {
                selectedImageData = try? await selectedPhoto?.loadTransferable(type: Data.self)
            }
            .alert("FakeNotif", isPresented: Binding(get: { alertMessage != nil }, set: { if !$0 { alertMessage = nil } })) {
                Button("OK") { alertMessage = nil }
            } message: {
                Text(alertMessage ?? "")
            }
        }
    }

    private func sendNotifications() {
        guard let request = parseRequest() else { return }
        notificationCenter.requestAuthorization(options: [.alert, .sound]) { granted, error in
            DispatchQueue.main.async {
                if let error { alertMessage = "Izin notifikasi gagal: \(error.localizedDescription)"; return }
                guard granted else { alertMessage = "Izin notifikasi ditolak. Aktifkan di Settings untuk testing."; return }
                isSending = true
                schedule(request)
            }
        }
    }

    private func parseRequest() -> DemoRequest? {
        guard let fixed = Double(amount), fixed >= 0 else { return invalid("Nominal harus berupa angka nol atau lebih") }
        guard let count = Int(notificationCount), count >= 1 else { return invalid("Jumlah notifikasi harus minimal 1") }
        guard let delay = Double(delaySeconds), delay >= 0 else { return invalid("Jeda harus berupa angka nol atau lebih") }
        let minValue = randomAmount ? Double(minAmount) : fixed
        let maxValue = randomAmount ? Double(maxAmount) : fixed
        guard let minValue, let maxValue, minValue >= 0, maxValue >= minValue else { return invalid("Rentang nominal tidak valid") }
        if useCustomMessage && customMessage.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty { return invalid("Pesan custom tidak boleh kosong") }
        return DemoRequest(appName: appName.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty ? "Bank Notification" : appName,
                           title: title.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty ? "[DEMO] Transfer Masuk" : title,
                           customMessage: useCustomMessage ? customMessage : nil, fixedAmount: fixed,
                           randomAmount: randomAmount, minAmount: minValue, maxAmount: maxValue,
                           count: count, delay: delay)
    }

    private func invalid(_ message: String) -> DemoRequest? { alertMessage = message; return nil }

    private func schedule(_ request: DemoRequest) {
        stopNotifications()
        for index in 0..<request.count {
            let currentAmount = request.randomAmount ? Double.random(in: request.minAmount...request.maxAmount) : request.fixedAmount
            let content = UNMutableNotificationContent()
            content.title = request.title
            content.subtitle = "[DEMO] \(request.appName)"
            content.body = request.customMessage ?? "Simulasi dana masuk melalui layanan transfer sebesar \(format(currentAmount))"
            content.sound = .default
            let interval = max(1, (index == 0 ? 1 : request.delay) * Double(index + 1))
            let trigger = UNTimeIntervalNotificationTrigger(timeInterval: interval, repeats: false)
            notificationCenter.add(UNNotificationRequest(identifier: "demo-\(UUID().uuidString)", content: content, trigger: trigger))
        }
        isSending = false
        alertMessage = "\(request.count) notifikasi DEMO dijadwalkan."
    }

    private func stopNotifications() {
        notificationCenter.removeAllPendingNotificationRequests()
        isSending = false
    }

    private func format(_ value: Double) -> String {
        let formatter = NumberFormatter()
        formatter.locale = Locale(identifier: "id_ID")
        formatter.numberStyle = .currency
        formatter.currencySymbol = "Rp"
        formatter.maximumFractionDigits = 2
        return formatter.string(from: NSNumber(value: value)) ?? "Rp 0,00"
    }
}

private struct DemoRequest {
    let appName: String
    let title: String
    let customMessage: String?
    let fixedAmount: Double
    let randomAmount: Bool
    let minAmount: Double
    let maxAmount: Double
    let count: Int
    let delay: Double
}
