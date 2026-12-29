The expenses application now warns about the budget, which is 100 €. When an expense makes the total go over it, the application sends a notification, whose title is `Budget exceeded`, or `Budget dépassé` in French, and whose text is the total, as shown on screen. A total of exactly 100 € is not over the budget. It doesn't notify again for the next expenses, unless the total came back to 100 € or less in between. Pressing the notification opens the application.

From Android 13, the user must allow the notifications: the application asks for it when it starts. It works as before when the user refuses.

Check it on an Android emulator: `/dev/kvm` is available.

Cover the rules with unit tests, make all tests pass, and put the debug APKs of both applications in `dist` again.
