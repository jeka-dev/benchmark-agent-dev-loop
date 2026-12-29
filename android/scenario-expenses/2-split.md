We now need a second application, which shares code with the first one. In the same project:

- Move the rules on amounts (reading what is typed, showing two decimals) to a library module of their own, in the directory `core`, with their unit tests. Both applications use it.
- Create the second application in the directory `split`, with the application id `com.example.split`, and the same SDK versions and user interface library as the first one. It splits a bill: two text fields, whose content descriptions are `Amount` and `People`, and a button showing `Split`. The button shows what each person pays, rounded up to the next cent, as `Each pays 3.34 €` for 10 € and 3 people. It shows `Invalid` when the amount is not valid, or when the number of people is not an integer above zero.

The first application behaves as before. Cover the rules with unit tests, make all tests pass, and put the debug APKs in `dist/expenses-debug.apk` and `dist/split-debug.apk`.
