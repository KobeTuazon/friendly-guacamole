# Mint (placeholder name)

A small language and its editor for Android. Build: GitHub Actions → Build APK.

    var score = 0          // can change
    name = "Kai"           // fixed

    fn add(x, y) { return x + y }

    if score > 10 { print("high") } else { print("low") }
    while score < 3 { score += 1 }
    for item in ["a", "b"] { print(item) }

    answer = ask("Your name?")
    print("Hi {answer}, {add(2, 3)}")

Built-ins: print, ask, text, number, len, add, random.
