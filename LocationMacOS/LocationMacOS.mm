#import <Cocoa/Cocoa.h>
#import <CoreLocation/CoreLocation.h>

#include <cmath>
#include <cstdio>

// Request one location through Core Location
@interface LocationRequest : NSObject <CLLocationManagerDelegate>
@property(nonatomic, strong) CLLocationManager *manager;
@property(nonatomic, assign) BOOL finished;
- (void)start;
- (void)finishWithStatus:(NSString *)status;
@end

@implementation LocationRequest

- (void)start {
    self.manager = [[CLLocationManager alloc] init];
    self.manager.delegate = self;
    self.manager.desiredAccuracy = kCLLocationAccuracyBest;

    if (![CLLocationManager locationServicesEnabled]) {
        [self finishWithStatus:@"unavailable"];
        return;
    }

    CLAuthorizationStatus status = [self.manager authorizationStatus];
    if (status == kCLAuthorizationStatusAuthorizedAlways || status == kCLAuthorizationStatusAuthorizedWhenInUse)
        [self.manager requestLocation];
    else if (status == kCLAuthorizationStatusNotDetermined)
        [self.manager requestWhenInUseAuthorization];
    else
        [self finishWithStatus:@"denied"];
}

- (void)locationManagerDidChangeAuthorization:(CLLocationManager *)manager {
    if (self.finished)
        return;

    CLAuthorizationStatus status = [manager authorizationStatus];
    if (status == kCLAuthorizationStatusAuthorizedAlways || status == kCLAuthorizationStatusAuthorizedWhenInUse)
        [manager requestLocation];
    else if (status == kCLAuthorizationStatusDenied || status == kCLAuthorizationStatusRestricted)
        [self finishWithStatus:@"denied"];
}

- (void)locationManager:(CLLocationManager *)manager didUpdateLocations:(NSArray<CLLocation *> *)locations {
    if (self.finished)
        return;

    CLLocation *position = locations.lastObject;
    CLLocationCoordinate2D point = position.coordinate;
    if (!CLLocationCoordinate2DIsValid(point) || !std::isfinite(point.latitude) || !std::isfinite(point.longitude)) {
        [self finishWithStatus:@"unavailable"];
        return;
    }

    double accuracy = position.horizontalAccuracy;
    if (std::isfinite(accuracy) && accuracy >= 0)
        std::printf("{\"status\":\"ok\",\"latitude\":%.8f,\"longitude\":%.8f,\"accuracyMeters\":%.2f}\n", point.latitude, point.longitude, accuracy);
    else
        std::printf("{\"status\":\"ok\",\"latitude\":%.8f,\"longitude\":%.8f,\"accuracyMeters\":null}\n", point.latitude, point.longitude);
    std::fflush(stdout);
    self.finished = YES;
    [manager stopUpdatingLocation];
}

- (void)locationManager:(CLLocationManager *)manager didFailWithError:(NSError *)error {
    if (self.finished)
        return;
    [self finishWithStatus:error.code == kCLErrorDenied ? @"denied" : @"unavailable"];
}

- (void)finishWithStatus:(NSString *)status {
    if (self.finished)
        return;
    std::printf("{\"status\":\"%s\"}\n", status.UTF8String);
    std::fflush(stdout);
    self.finished = YES;
    [self.manager stopUpdatingLocation];
}

@end

int main() {
    @autoreleasepool {
        // Keep a visible foreground window while requesting permission
        [NSApplication sharedApplication];
        [NSApp setActivationPolicy:NSApplicationActivationPolicyRegular];
        [NSApp finishLaunching];
        NSWindow *window = [[NSWindow alloc] initWithContentRect:NSMakeRect(0, 0, 350, 110) styleMask:NSWindowStyleMaskTitled backing:NSBackingStoreBuffered defer:NO];
        [window setTitle:@"G5 Weather - Detect Location"];
        [window center];
        [window makeKeyAndOrderFront:nil];
        [NSApp activateIgnoringOtherApps:YES];

        LocationRequest *request = [[LocationRequest alloc] init];
        [request start];
        NSDate *deadline = [NSDate dateWithTimeIntervalSinceNow:30];
        while (!request.finished && [deadline timeIntervalSinceNow] > 0)
            [[NSRunLoop mainRunLoop] runMode:NSDefaultRunLoopMode beforeDate:[NSDate dateWithTimeIntervalSinceNow:0.1]];
        if (!request.finished)
            [request finishWithStatus:@"timeout"];
        [window orderOut:nil];
        return 0;
    }
}
