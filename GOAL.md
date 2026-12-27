# The goal of Nodroid

Build an open-source Android operating system that gets better for its owner every day. The phone should feel immediate, run the apps people rely on, and give each person a team of software agents that can improve the system on their behalf, day and night.

We want people to be able to change how their phone works by describing what frustrates them. They should be able to inspect the result, keep it, change it again, or undo it.

## What that should feel like

Imagine telling your phone something on the way to work.

> When I connect my headphones at the gym, I always open the same two apps and silence the same notifications. Make that easier.

The phone proposes a routine and shows exactly when it would run, which apps it would open, and which notifications would still get through. You try it once and adjust the exceptions. From then on, a local rule runs it immediately, even offline.

Now imagine a request that requires engineering.

> Search feels slow since the last update. Find out why and fix it.

With permission, an agent reproduces the delay, measures it, changes the search code, and tests a candidate build overnight. In the morning you can see what changed, how much time it saved, and whether it cost battery life or memory. You can try the build and return to the previous version.

Both requests belong in the same operating system. Sometimes the right answer is a setting. Sometimes it is new software.

## Agents are part of the operating system

Nodroid should manage agents as first-class system entities. Each agent has an identity, a purpose, scoped permissions, memory, a schedule, a resource budget, and a visible history. The owner can inspect, pause, cancel, or revoke any agent's work from one place.

Agents should be able to coordinate work across applications through explicit system actions and events. A personal agent can organize a workspace, an engineering agent can build a missing feature, and a testing agent can look for regressions. The system enforces what each can do and which data it can access.

The owner chooses where computation happens. Routine actions stay on the phone. Longer jobs can run on a personal computer or a private server while the phone sleeps. We want to support Codex, Claude, and local models through interchangeable integrations, using subscriptions where supported and APIs where needed. The owner controls spending and what data leaves the device.

## Fast by design

Unlocking, typing, switching apps, searching locally, and running established routines must work without waiting for a model or a network connection. Agents should turn repeated decisions into efficient local actions.

We will measure responsiveness on real hardware, including slow interactions that averages hide. We will track dropped frames, memory, heat, and battery use alongside latency. A faster search that drains the battery all afternoon is a trade-off the owner should see.

## Continuous improvement under the owner's control

1. Start with an explicit request or an issue found through opt-in diagnostics.
2. Define what a successful change would look like and record a baseline.
3. Try the smallest useful change in an isolated environment.
4. Test it on a virtual device and verify hardware-dependent claims on a physical phone.
5. Show the change, the evidence, and the recovery plan. Apply it within the owner's chosen approval policy.
6. Check the result after deployment and keep a way back to a working configuration.

Keep personal preferences, routines, and interface modules independently versioned so everyday improvements can ship without rebuilding Android. Keep privileged releases, permission enforcement, signing keys, and recovery outside the control of the agents proposing changes. An agent cannot grant itself more access or approve its own privileged update.

## Build on Android and work in the open

Omarchy shows how much the experience of using a computer can change while keeping a mature Linux foundation. We want to bring that freedom to phones through a coherent interface, universal search, adaptable workspaces, and consistent themes.

Preserve Android's application runtime, security boundaries, and hardware support wherever possible. Evaluate AOSP, GrapheneOS, and LineageOS against the same requirements before choosing a base. Start with one supported phone and a virtual device.

Everyday app compatibility is a design goal. We want an optional path to Google Play, Gmail, Maps, and other Google services. We will publish what actually works, including limitations around banking apps, contactless payments, and device certification. Proprietary services and device firmware have separate licensing requirements.

Develop the OS changes, agent runtime, tools, and tests in public. Keep each person's data and adaptations private by default. Let owners contribute useful improvements upstream without sharing personal history.

## First milestone

On a test device, ask Nodroid to change how local app search ranks results. Have an agent modify the implementation, build and test it in isolation, and present a before-and-after preview. The owner should be able to install the improvement, use it offline, and undo it without editing code or opening a development environment.

That is the first test of the larger idea. Can someone make their phone work better for them simply by explaining what they want?
