#import <Cocoa/Cocoa.h>
#import <CoreLocation/CoreLocation.h>

#include <cmath>
#include <cstdio>

// Run a foreground AppKit application and obtain one location
@interface LocationRequest : NSObject <NSApplicationDelegate, CLLocationManagerDelegate>
@property(nonatomic, strong) NSWindow *window;
@property(nonatomic, strong) CLLocationManager *manager;
@property(nonatomic, strong) NSTimer *timer;
@property(nonatomic, assign) BOOL started;
@property(nonatomic, assign) BOOL finished;
- (void)start;
- (void)finishWithStatus:(NSString *)status;
- (void)finish;
@end

@implementation LocationRequest

- (void)applicationDidFinishLaunching:(NSNotification *)notification {
    NSBundle *bundle = [NSBundle mainBundle];
    std::fprintf(stderr, "[LocationMacOS] Bundle: %s\n", (bundle.bundleIdentifier ?: @"missing").UTF8String);
    std::fprintf(stderr, "[LocationMacOS] Usage description present: %s\n", [bundle objectForInfoDictionaryKey:@"NSLocationUsageDescription"] ? "yes" : "no");

    // Show a small status window while macOS obtains permission and location
    self.window = [[NSWindow alloc] initWithContentRect:NSMakeRect(0, 0, 410, 110) styleMask:NSWindowStyleMaskTitled backing:NSBackingStoreBuffered defer:NO];
    self.window.title = @"G5 Weather - Detect Location";
    NSTextField *label = [NSTextField wrappingLabelWithString:@"Detecting your current location.\nIf macOS asks for location access, choose Allow or Don't Allow."];
    label.frame = NSMakeRect(20, 15, 370, 80);
    label.alignment = NSTextAlignmentCenter;
    [self.window.contentView addSubview:label];
    [self.window center];
    [self.window makeKeyAndOrderFront:nil];

    // Bound the entire authorization and positioning request
    self.timer = [NSTimer timerWithTimeInterval:45.0 repeats:NO block:^(NSTimer *timer) {
        std::fprintf(stderr, "[LocationMacOS] Timeout; started=%d, authorization=%d\n", (int)self.started, self.manager ? (int)self.manager.authorizationStatus : -1);
        [self finishWithStatus:@"timeout"];
    }];
    [[NSRunLoop mainRunLoop] addTimer:self.timer forMode:NSRunLoopCommonModes];
    [NSApp activateIgnoringOtherApps:YES];
    dispatch_async(dispatch_get_main_queue(), ^{
        if (NSApp.isActive)
            [self start];
    });
}

- (void)applicationDidBecomeActive:(NSNotification *)notification {
    if (self.window)
        [self start];
}

- (void)start {
    if (self.started || self.finished)
        return;
    self.started = YES;
    self.manager = [[CLLocationManager alloc] init];
    self.manager.delegate = self;
    self.manager.desiredAccuracy = kCLLocationAccuracyBest;
    CLAuthorizationStatus status = self.manager.authorizationStatus;
    std::fprintf(stderr, "[LocationMacOS] Active=%d, initial authorization=%d\n", (int)NSApp.isActive, (int)status);
    if (status == kCLAuthorizationStatusDenied || status == kCLAuthorizationStatusRestricted) {
        [self finishWithStatus:@"denied"];
        return;
    }

    // macOS requests authorization automatically when a location service starts
    std::fprintf(stderr, "[LocationMacOS] Starting location updates\n");
    [self.manager startUpdatingLocation];
}

- (void)locationManagerDidChangeAuthorization:(CLLocationManager *)manager {
    if (self.finished)
        return;
    CLAuthorizationStatus status = manager.authorizationStatus;
    std::fprintf(stderr, "[LocationMacOS] Authorization callback: %d\n", (int)status);
    if (status == kCLAuthorizationStatusDenied || status == kCLAuthorizationStatusRestricted)
        [self finishWithStatus:@"denied"];
}

- (void)locationManager:(CLLocationManager *)manager didUpdateLocations:(NSArray<CLLocation *> *)locations {
    if (self.finished)
        return;
    CLLocation *position = locations.lastObject;
    if (!position)
        return;
    CLLocationCoordinate2D point = position.coordinate;
    double accuracy = position.horizontalAccuracy;
    if (!CLLocationCoordinate2DIsValid(point) || !std::isfinite(point.latitude) || !std::isfinite(point.longitude) || !std::isfinite(accuracy) || accuracy < 0)
        return;

    std::fprintf(stderr, "[LocationMacOS] Valid location received\n");
    std::printf("{\"status\":\"ok\",\"latitude\":%.8f,\"longitude\":%.8f,\"accuracyMeters\":%.2f}\n", point.latitude, point.longitude, accuracy);
    [self finish];
}

- (void)locationManager:(CLLocationManager *)manager didFailWithError:(NSError *)error {
    if (self.finished)
        return;
    std::fprintf(stderr, "[LocationMacOS] Error: %s (%ld): %s\n", error.domain.UTF8String, (long)error.code, error.localizedDescription.UTF8String);
    if ([error.domain isEqualToString:kCLErrorDomain] && error.code == kCLErrorLocationUnknown)
        return; // temporary failure; keep waiting for a valid fix
    [self finishWithStatus:[error.domain isEqualToString:kCLErrorDomain] && error.code == kCLErrorDenied ? @"denied" : @"unavailable"];
}

- (void)finishWithStatus:(NSString *)status {
    if (self.finished)
        return;
    std::printf("{\"status\":\"%s\"}\n", status.UTF8String);
    [self finish];
}

- (void)finish {
    self.finished = YES;
    std::fflush(stdout);
    std::fflush(stderr);
    [self.timer invalidate];
    self.timer = nil;
    [self.manager stopUpdatingLocation];
    [self.window orderOut:nil];
    [NSApp terminate:nil];
}

@end

int main() {
    @autoreleasepool {
        [NSApplication sharedApplication];
        [NSApp setActivationPolicy:NSApplicationActivationPolicyRegular];
        LocationRequest *request __attribute__((objc_precise_lifetime)) = [[LocationRequest alloc] init];
        NSApp.delegate = request;
        [NSApp run];
        return 0;
    }
}
