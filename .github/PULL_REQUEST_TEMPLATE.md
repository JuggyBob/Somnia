## Summary
Describe what this pull request changes and why.

## Type of Change
- [ ] Bug fix
- [ ] New feature or enhancement
- [ ] Audio DSP / playback / timer improvement
- [ ] UI / accessibility / localization / typography polish
- [ ] Documentation / repository maintenance

## Checklist
- [ ] Core audio & presets remain offline-first (no accounts, analytics, or mandatory network calls)
- [ ] Interactive controls keep at least 48dp touch targets and accessibility descriptions
- [ ] User-facing strings are localized across all 10 supported languages (`res/values*/strings.xml`)
- [ ] Animations honor `LocalExpressiveAnimations` and system reduced-motion settings
- [ ] Checked layout and dialog scrolling on narrow screens, larger system font scales, and selectable fonts (where UI changed)
- [ ] Ran `gradle :app:assembleDebug` and unit tests (`com.example.SomniaDspUnitTest`, `com.example.ExampleUnitTest`) locally
