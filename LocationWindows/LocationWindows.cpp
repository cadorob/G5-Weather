#define WIN32_LEAN_AND_MEAN
#define NOMINMAX
#include <Windows.h>
#include <winrt/Windows.Devices.Geolocation.h>
#include <winrt/Windows.Foundation.h>

#include <chrono>
#include <cmath>
#include <iomanip>
#include <memory>
#include <sstream>
#include <stdexcept>
#include <string>
#include <string_view>

#pragma comment(lib, "windowsapp.lib")

// Create the location request window
class LocationWindow {
public:
    explicit LocationWindow(HINSTANCE instance) {
        WNDCLASSW windowClass{};
        windowClass.lpfnWndProc = WindowProcedure;
        windowClass.hInstance = instance;
        windowClass.lpszClassName = L"G5WeatherLocationWindow";
        windowClass.hCursor = LoadCursorW(nullptr, IDC_ARROW);
        if (!RegisterClassW(std::addressof(windowClass)) && GetLastError() != ERROR_CLASS_ALREADY_EXISTS)
            throw std::runtime_error("Unable to register helper window");

        window_ = CreateWindowExW(0, windowClass.lpszClassName, L"G5 Weather - Detect Location", WS_OVERLAPPED | WS_CAPTION | WS_SYSMENU, CW_USEDEFAULT, CW_USEDEFAULT, 395, 135, nullptr, nullptr, instance, nullptr);
        if (!window_)
            throw std::runtime_error("Unable to create helper window");

        CreateWindowExW(0, L"STATIC", L"Requesting access to Windows location services...", WS_CHILD | WS_VISIBLE | SS_CENTER, 15, 28, 360, 45, window_, nullptr, instance, nullptr);
        ShowWindow(window_, SW_SHOWNORMAL);
        UpdateWindow(window_);
        SetForegroundWindow(window_);
    }

    LocationWindow(LocationWindow const&) = delete;
    LocationWindow& operator=(LocationWindow const&) = delete;

    ~LocationWindow() {
        if (window_ && IsWindow(window_))
            DestroyWindow(window_);
    }

private:
    HWND window_{};

    // Handle window close messages
    static LRESULT CALLBACK WindowProcedure(HWND window, UINT message, WPARAM wParam, LPARAM lParam) {
        if (message == WM_CLOSE) {
            DestroyWindow(window);
            return 0;
        }
        if (message == WM_DESTROY) {
            PostQuitMessage(0);
            return 0;
        }
        return DefWindowProcW(window, message, wParam, lParam);
    }
};

// Wait for Windows location requests
template<typename T>
T WaitForOperation(winrt::Windows::Foundation::IAsyncOperation<T> const& operation, std::chrono::seconds timeout) {
    auto deadline = std::chrono::steady_clock::now() + timeout;
    while (operation.Status() == winrt::Windows::Foundation::AsyncStatus::Started) {
        if (std::chrono::steady_clock::now() >= deadline) {
            operation.Cancel();
            throw std::runtime_error("Location operation timed out");
        }
        MSG message{};
        while (PeekMessageW(std::addressof(message), nullptr, 0, 0, PM_REMOVE)) {
            if (message.message == WM_QUIT) {
                operation.Cancel();
                throw std::runtime_error("User cancelled location detection");
            }
            TranslateMessage(std::addressof(message));
            DispatchMessageW(std::addressof(message));
        }
        MsgWaitForMultipleObjectsEx(0, nullptr, 50, QS_ALLINPUT, MWMO_INPUTAVAILABLE);	// wait for more window messages
    }
    if (operation.Status() != winrt::Windows::Foundation::AsyncStatus::Completed)
        throw std::runtime_error("Location operation could not complete");
    return operation.GetResults();
}

// Send the result back to Java
void WriteJson(std::string_view output) {
    HANDLE stream = GetStdHandle(STD_OUTPUT_HANDLE);
    if (!stream || stream == INVALID_HANDLE_VALUE)
        return;
    DWORD written{};
    WriteFile(stream, output.data(), static_cast<DWORD>(output.size()), std::addressof(written), nullptr);
}

// Run the Windows location request
int WINAPI wWinMain(HINSTANCE instance, HINSTANCE, PWSTR, int) {
    try {
        winrt::init_apartment(winrt::apartment_type::single_threaded);
        LocationWindow window(instance);

        // Ask Windows for location permission
        auto access = WaitForOperation(winrt::Windows::Devices::Geolocation::Geolocator::RequestAccessAsync(), std::chrono::seconds(25));
        if (access != winrt::Windows::Devices::Geolocation::GeolocationAccessStatus::Allowed) {
            WriteJson("{\"status\":\"denied\"}\n");
            return 0;
        }

        // Get the device coordinates
        winrt::Windows::Devices::Geolocation::Geolocator locator;
        locator.DesiredAccuracy(winrt::Windows::Devices::Geolocation::PositionAccuracy::High);
        auto position = WaitForOperation(locator.GetGeopositionAsync(std::chrono::minutes(5), std::chrono::seconds(12)), std::chrono::seconds(14));
        auto coordinates = position.Coordinate().Point().Position();
        double accuracy = position.Coordinate().Accuracy();
        if (!std::isfinite(coordinates.Latitude) || !std::isfinite(coordinates.Longitude) || coordinates.Latitude < -90 || coordinates.Latitude > 90 || coordinates.Longitude < -180 || coordinates.Longitude > 180)
            throw std::runtime_error("Invalid Windows location coordinates");

        // Format the coordinates as JSON
        std::ostringstream result;
        result << std::fixed << std::setprecision(8) << "{\"status\":\"ok\",\"latitude\":" << coordinates.Latitude << ",\"longitude\":" << coordinates.Longitude << ",\"accuracyMeters\":";
        if (std::isfinite(accuracy) && accuracy >= 0)
            result << accuracy;
        else
            result << "null";
        result << "}\n";
        WriteJson(result.str());
    } catch (winrt::hresult_error const&) {
        WriteJson("{\"status\":\"unavailable\"}\n");
    } catch (std::exception const&) {
        // Report failed location request
        WriteJson("{\"status\":\"unavailable\"}\n");
    }
    return 0;
}
