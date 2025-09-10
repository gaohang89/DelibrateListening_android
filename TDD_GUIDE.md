# Test-Driven Development (TDD) Guide for Android/Kotlin Projects

## Table of Contents
1. [Understanding TDD](#understanding-tdd)
2. [Current Project Analysis](#current-project-analysis)
3. [TDD Cycle in Practice](#tdd-cycle-in-practice)
4. [Android-Specific TDD Considerations](#android-specific-tdd-considerations)
5. [Fixing Current Test Issues](#fixing-current-test-issues)
6. [Best Practices](#best-practices)
7. [Practical Implementation Steps](#practical-implementation-steps)

## Understanding TDD

### What is TDD?
Test-Driven Development is a software development methodology where you:
1. **Write a failing test** (Red)
2. **Write minimal code to make it pass** (Green)
3. **Refactor while keeping tests green** (Refactor)

### Benefits of TDD
- **Better Design**: Forces you to think about interfaces and dependencies
- **Higher Code Quality**: Ensures every line of code is tested
- **Faster Debugging**: Immediate feedback when something breaks
- **Living Documentation**: Tests serve as examples of how code should work
- **Confidence in Refactoring**: Safe to change code with comprehensive test coverage

## Current Project Analysis

### Architecture Overview
Your project follows **Clean Architecture** with:
```
Presentation Layer (UI)
    ↓
Domain Layer (Use Cases, Interfaces)
    ↓
Data Layer (Repositories, Services)
```

### Current Test Structure
```
app/src/test/java/
├── ExampleUnitTest.kt
├── data/
│   ├── repository/
│   │   └── AILearningNotesRepositoryImplTest.kt
│   └── service/
│       ├── AIServiceImplTest.kt
│       ├── AudioCaptureServiceTest.kt
│       ├── SpeechToTextServiceImplTest.kt
│       └── TextToSpeechServiceImplTest.kt
└── domain/
    └── usecase/
        └── AIButtonUseCaseTest.kt
```

### Current Issues Identified

#### 1. **Dependency Injection Problems**
- Tests are trying to mock dependencies that are created internally
- Example: `TextToSpeechServiceImpl` creates its own `TextToSpeech` instance
- **Solution**: Use constructor injection for all dependencies

#### 2. **Android Framework Dependencies**
- Services depend on Android Context and framework classes
- Hard to test without proper abstraction
- **Solution**: Create abstractions and use dependency injection

#### 3. **Asynchronous Testing Issues**
- Flow-based APIs not properly tested
- Callback-based Android APIs not mocked correctly
- **Solution**: Use proper coroutine testing and callback mocking

## TDD Cycle in Practice

### Red-Green-Refactor Cycle

#### 1. Red Phase (Write Failing Test)
```kotlin
@Test
fun `should return success when text is synthesized successfully`() = runTest {
    // Arrange
    val inputText = "Hello World"
    val expectedFile = File("output.wav")
    
    // Act & Assert
    val results = textToSpeechService.synthesizeSpeech(inputText, true, true).toList()
    
    assertTrue(results.any { it is TextToSpeechResult.Success })
}
```

#### 2. Green Phase (Make Test Pass)
```kotlin
class TextToSpeechServiceImpl(
    private val ttsEngine: TTSEngine // Injected dependency
) : TextToSpeechService {
    
    override suspend fun synthesizeSpeech(
        text: String, 
        useLocalFirst: Boolean, 
        saveToFile: Boolean
    ): Flow<TextToSpeechResult> = flow {
        emit(TextToSpeechResult.Processing(0.1f))
        
        try {
            val result = ttsEngine.synthesize(text, saveToFile)
            emit(TextToSpeechResult.Success(result))
        } catch (e: Exception) {
            emit(TextToSpeechResult.Error(e.message ?: "Unknown error"))
        }
    }
}
```

#### 3. Refactor Phase
- Extract common patterns
- Improve naming
- Remove duplication
- Ensure tests still pass

## Android-Specific TDD Considerations

### 1. **Dependency Injection with Hilt**
```kotlin
// Production code
@Singleton
class TextToSpeechServiceImpl @Inject constructor(
    private val ttsEngine: TTSEngine,
    private val fileManager: FileManager
) : TextToSpeechService

// Test code
class TextToSpeechServiceImplTest {
    private val mockTTSEngine = mockk<TTSEngine>()
    private val mockFileManager = mockk<FileManager>()
    
    private lateinit var service: TextToSpeechServiceImpl
    
    @Before
    fun setup() {
        service = TextToSpeechServiceImpl(mockTTSEngine, mockFileManager)
    }
}
```

### 2. **Testing Coroutines and Flows**
```kotlin
@Test
fun `should emit processing then success states`() = runTest {
    // Arrange
    every { mockTTSEngine.synthesize(any(), any()) } returns File("test.wav")
    
    // Act
    val results = service.synthesizeSpeech("test", true, true).toList()
    
    // Assert
    assertEquals(2, results.size)
    assertTrue(results[0] is TextToSpeechResult.Processing)
    assertTrue(results[1] is TextToSpeechResult.Success)
}
```

### 3. **Mocking Android Framework Classes**
```kotlin
// Create wrapper interfaces
interface TTSEngine {
    suspend fun synthesize(text: String, saveToFile: Boolean): File?
    fun isAvailable(): Boolean
}

// Implementation wraps Android TTS
class AndroidTTSEngine @Inject constructor(
    @ApplicationContext private val context: Context
) : TTSEngine {
    private val textToSpeech = TextToSpeech(context) { /* init */ }
    
    override suspend fun synthesize(text: String, saveToFile: Boolean): File? {
        // Implementation using Android TTS
    }
}
```

## Fixing Current Test Issues

### Issue 1: TextToSpeechServiceImpl Testing

**Problem**: Service creates TextToSpeech internally, can't be mocked

**Solution**: Extract TTS functionality to injectable interface

```kotlin
// 1. Create abstraction
interface TTSEngine {
    suspend fun speak(text: String, params: TTSParams): Flow<TTSResult>
    fun isAvailable(): Boolean
    fun setConfig(config: TTSConfig)
}

// 2. Update service to use injection
class TextToSpeechServiceImpl @Inject constructor(
    private val ttsEngine: TTSEngine
) : TextToSpeechService {
    // Implementation uses injected engine
}

// 3. Test becomes mockable
class TextToSpeechServiceImplTest {
    private val mockTTSEngine = mockk<TTSEngine>()
    private lateinit var service: TextToSpeechServiceImpl
    
    @Before
    fun setup() {
        service = TextToSpeechServiceImpl(mockTTSEngine)
    }
}
```

### Issue 2: Asynchronous Flow Testing

**Problem**: Flows not completing in tests

**Solution**: Proper flow testing with timeouts and completion

```kotlin
@Test
fun `should handle TTS flow correctly`() = runTest {
    // Arrange
    val expectedResults = listOf(
        TTSResult.Processing(0.1f),
        TTSResult.Speaking,
        TTSResult.Success(File("test.wav"))
    )
    
    every { mockTTSEngine.speak(any(), any()) } returns flowOf(*expectedResults.toTypedArray())
    
    // Act
    val actualResults = service.synthesizeSpeech("test", true, true)
        .take(3) // Limit to expected number of emissions
        .toList()
    
    // Assert
    assertEquals(expectedResults.size, actualResults.size)
    expectedResults.forEachIndexed { index, expected ->
        assertEquals(expected::class, actualResults[index]::class)
    }
}
```

## Best Practices

### 1. **Test Structure (AAA Pattern)**
```kotlin
@Test
fun `should do something when condition is met`() = runTest {
    // Arrange - Set up test data and mocks
    val input = "test input"
    every { mockDependency.method(input) } returns expectedOutput
    
    // Act - Execute the code under test
    val result = serviceUnderTest.performAction(input)
    
    // Assert - Verify the results
    assertEquals(expectedOutput, result)
    verify { mockDependency.method(input) }
}
```

### 2. **Test Naming Convention**
- Use descriptive names: `should return error when input is invalid`
- Include condition and expected outcome
- Use backticks for readable test names in Kotlin

### 3. **Test Categories**

#### Unit Tests (Fast, Isolated)
```kotlin
// Test single class in isolation
class CalculatorTest {
    @Test
    fun `should add two numbers correctly`() {
        val calculator = Calculator()
        val result = calculator.add(2, 3)
        assertEquals(5, result)
    }
}
```

#### Integration Tests (Medium, Multiple Components)
```kotlin
// Test interaction between components
class AIButtonUseCaseTest {
    @Test
    fun `should process complete AI workflow`() = runTest {
        // Test use case with real repository and mocked services
    }
}
```

### 4. **Mock Strategy**
- **Mock external dependencies** (network, database, Android framework)
- **Use real objects for simple data classes** (models, configurations)
- **Spy on partial mocking** when you need some real behavior

```kotlin
// Mock external service
private val mockNetworkService = mockk<NetworkService>()

// Use real data class
private val config = AIServiceConfig(
    promptTemplate = "test template",
    maxTokens = 100
)

// Spy for partial mocking
private val spyRepository = spyk(RealRepository())
```

## Practical Implementation Steps

### Step 1: Fix Dependency Injection

1. **Identify hard dependencies** in your services
2. **Create abstractions** for Android framework classes
3. **Update constructors** to inject dependencies
4. **Create test doubles** for abstractions

### Step 2: Implement TDD for New Features

1. **Start with a failing test** for the simplest case
2. **Write minimal implementation** to pass
3. **Add more test cases** for edge cases
4. **Refactor** when you have good coverage

### Step 3: Improve Existing Tests

1. **Fix failing tests** by addressing dependency issues
2. **Add missing test cases** for better coverage
3. **Refactor test code** to reduce duplication
4. **Add integration tests** for critical workflows

### Step 4: Establish TDD Workflow

1. **Before writing any new code**, write a test
2. **Run tests frequently** (ideally on every save)
3. **Keep test runs fast** (under 10 seconds for unit tests)
4. **Use continuous integration** to run tests on every commit

### Example TDD Session

Let's implement a new feature using TDD:

```kotlin
// 1. Write failing test
@Test
fun `should validate API key format`() {
    val validator = APIKeyValidator()
    val result = validator.isValid("sk-1234567890abcdef")
    assertTrue(result)
}

// 2. Implement minimal code
class APIKeyValidator {
    fun isValid(apiKey: String): Boolean {
        return apiKey.startsWith("sk-") && apiKey.length >= 16
    }
}

// 3. Add more tests
@Test
fun `should reject invalid API key format`() {
    val validator = APIKeyValidator()
    assertFalse(validator.isValid("invalid-key"))
    assertFalse(validator.isValid(""))
    assertFalse(validator.isValid("sk-123")) // too short
}

// 4. Refactor if needed
class APIKeyValidator {
    companion object {
        private const val MIN_LENGTH = 16
        private const val PREFIX = "sk-"
    }
    
    fun isValid(apiKey: String): Boolean {
        return apiKey.startsWith(PREFIX) && 
               apiKey.length >= MIN_LENGTH &&
               apiKey.substring(PREFIX.length).all { it.isLetterOrDigit() }
    }
}
```

## Conclusion

TDD is not just about testing—it's a design methodology that leads to:
- **Better architecture** through dependency injection
- **Cleaner interfaces** through test-first thinking
- **Higher confidence** in code changes
- **Faster development** in the long run

Start small, be consistent, and gradually build up your TDD skills. The investment in proper testing infrastructure will pay dividends as your project grows.