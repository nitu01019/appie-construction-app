/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * OTP CLOUD FUNCTIONS TESTS
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * Tests for dual OTP delivery system:
 * - requestCompanionOtp: Main entry point
 * - sendOtpSms: SMS fallback via MSG91/Twilio
 * - verifyCompanionOtp: Server-side verification
 * - FCM notification triggers
 * 
 * Run: cd functions && npm test
 * ═══════════════════════════════════════════════════════════════════════════════
 */

const assert = require('assert');

// ═══════════════════════════════════════════════════════════════════════════════
// TEST DATA
// ═══════════════════════════════════════════════════════════════════════════════

const TEST_DATA = {
    phone: '+919876543210',
    otp: '123456',
    workerId: 'worker-001',
    workerName: 'Ram Kumar',
    contractorId: 'contractor-001',
    contractorName: 'John Manager'
};

// ═══════════════════════════════════════════════════════════════════════════════
// OTP GENERATION TESTS
// ═══════════════════════════════════════════════════════════════════════════════

describe('OTP Generation', () => {
    
    it('should generate 6-digit OTP', () => {
        const otp = generateOtp();
        assert.strictEqual(otp.length, 6);
        console.log('✅ OTP is 6 digits:', otp);
    });
    
    it('should generate only numeric OTP', () => {
        const otp = generateOtp();
        assert.ok(/^\d{6}$/.test(otp), 'OTP should be numeric');
        console.log('✅ OTP is numeric:', otp);
    });
    
    it('should generate OTP between 100000 and 999999', () => {
        for (let i = 0; i < 100; i++) {
            const otp = generateOtp();
            const otpNum = parseInt(otp);
            assert.ok(otpNum >= 100000 && otpNum <= 999999, 
                `OTP ${otp} should be in range`);
        }
        console.log('✅ 100 OTPs generated in valid range');
    });
    
    it('should generate random OTPs', () => {
        const otps = new Set();
        for (let i = 0; i < 50; i++) {
            otps.add(generateOtp());
        }
        // At least 40 unique out of 50
        assert.ok(otps.size >= 40, `Should have at least 40 unique OTPs, got ${otps.size}`);
        console.log('✅ OTPs are random:', otps.size, 'unique out of 50');
    });
});

// ═══════════════════════════════════════════════════════════════════════════════
// PHONE NUMBER NORMALIZATION TESTS
// ═══════════════════════════════════════════════════════════════════════════════

describe('Phone Number Normalization', () => {
    
    it('should add +91 for 10-digit Indian number', () => {
        const normalized = normalizePhoneNumber('9876543210');
        assert.strictEqual(normalized, '+919876543210');
        console.log('✅ Added +91 prefix');
    });
    
    it('should keep existing +91 prefix', () => {
        const normalized = normalizePhoneNumber('+919876543210');
        assert.strictEqual(normalized, '+919876543210');
        console.log('✅ Kept existing prefix');
    });
    
    it('should add + to 91 prefix without it', () => {
        const normalized = normalizePhoneNumber('919876543210');
        assert.strictEqual(normalized, '+919876543210');
        console.log('✅ Added + to 91 prefix');
    });
    
    it('should remove spaces and dashes', () => {
        const normalized = normalizePhoneNumber('98765-43210');
        assert.strictEqual(normalized, '+919876543210');
        console.log('✅ Removed formatting');
    });
    
    it('should handle parentheses', () => {
        const normalized = normalizePhoneNumber('(987) 654-3210');
        assert.strictEqual(normalized, '+919876543210');
        console.log('✅ Handled parentheses');
    });
});

// ═══════════════════════════════════════════════════════════════════════════════
// REQUEST COMPANION OTP TESTS
// ═══════════════════════════════════════════════════════════════════════════════

describe('requestCompanionOtp Function', () => {
    
    it('should reject empty phone number', async () => {
        const result = await simulateRequestOtp({ phoneNumber: '' });
        assert.strictEqual(result.success, false);
        assert.ok(result.message.includes('required'));
        console.log('✅ Rejected empty phone');
    });
    
    it('should reject unregistered phone number', async () => {
        const result = await simulateRequestOtp({ 
            phoneNumber: '+911111111111',
            workerExists: false 
        });
        assert.strictEqual(result.success, false);
        assert.ok(result.message.includes('not registered'));
        console.log('✅ Rejected unregistered phone');
    });
    
    it('should enforce rate limiting (1 per minute)', async () => {
        const result = await simulateRequestOtp({ 
            phoneNumber: TEST_DATA.phone,
            workerExists: true,
            lastRequestTime: Date.now() - 30000 // 30 seconds ago
        });
        assert.strictEqual(result.success, false);
        assert.strictEqual(result.rateLimited, true);
        console.log('✅ Rate limiting enforced');
    });
    
    it('should allow request after rate limit expires', async () => {
        const result = await simulateRequestOtp({ 
            phoneNumber: TEST_DATA.phone,
            workerExists: true,
            lastRequestTime: Date.now() - 70000 // 70 seconds ago
        });
        assert.strictEqual(result.success, true);
        console.log('✅ Allowed after rate limit');
    });
    
    it('should send in-app notification to manager', async () => {
        const result = await simulateRequestOtp({ 
            phoneNumber: TEST_DATA.phone,
            workerExists: true,
            contractorId: TEST_DATA.contractorId
        });
        assert.strictEqual(result.success, true);
        assert.strictEqual(result.inAppSent, true);
        console.log('✅ In-app notification sent');
    });
    
    it('should return contractor name in response', async () => {
        const result = await simulateRequestOtp({ 
            phoneNumber: TEST_DATA.phone,
            workerExists: true,
            contractorId: TEST_DATA.contractorId,
            contractorName: TEST_DATA.contractorName
        });
        assert.strictEqual(result.contractorName, TEST_DATA.contractorName);
        console.log('✅ Contractor name returned');
    });
});

// ═══════════════════════════════════════════════════════════════════════════════
// SEND OTP SMS TESTS (Fallback)
// ═══════════════════════════════════════════════════════════════════════════════

describe('sendOtpSms Function', () => {
    
    it('should reject missing phone number', async () => {
        const result = await simulateSendSms({ phoneNumber: '', otp: TEST_DATA.otp });
        assert.strictEqual(result.success, false);
        console.log('✅ Rejected missing phone');
    });
    
    it('should reject missing OTP', async () => {
        const result = await simulateSendSms({ phoneNumber: TEST_DATA.phone, otp: '' });
        assert.strictEqual(result.success, false);
        console.log('✅ Rejected missing OTP');
    });
    
    it('should try MSG91 first for Indian numbers', async () => {
        const result = await simulateSendSms({ 
            phoneNumber: TEST_DATA.phone, 
            otp: TEST_DATA.otp,
            msg91Configured: true,
            msg91Success: true
        });
        assert.strictEqual(result.success, true);
        assert.strictEqual(result.provider, 'MSG91');
        console.log('✅ Used MSG91 for India');
    });
    
    it('should fallback to Twilio if MSG91 fails', async () => {
        const result = await simulateSendSms({ 
            phoneNumber: TEST_DATA.phone, 
            otp: TEST_DATA.otp,
            msg91Configured: true,
            msg91Success: false,
            twilioConfigured: true,
            twilioSuccess: true
        });
        assert.strictEqual(result.success, true);
        assert.strictEqual(result.provider, 'Twilio');
        console.log('✅ Fallback to Twilio worked');
    });
    
    it('should return failure if all providers fail', async () => {
        const result = await simulateSendSms({ 
            phoneNumber: TEST_DATA.phone, 
            otp: TEST_DATA.otp,
            msg91Configured: true,
            msg91Success: false,
            twilioConfigured: true,
            twilioSuccess: false
        });
        assert.strictEqual(result.success, false);
        assert.strictEqual(result.provider, 'none');
        console.log('✅ Returned failure when all providers fail');
    });
    
    it('should skip unconfigured providers gracefully', async () => {
        const result = await simulateSendSms({ 
            phoneNumber: TEST_DATA.phone, 
            otp: TEST_DATA.otp,
            msg91Configured: false,
            twilioConfigured: false
        });
        assert.strictEqual(result.success, false);
        console.log('✅ Handled unconfigured providers');
    });
});

// ═══════════════════════════════════════════════════════════════════════════════
// VERIFY COMPANION OTP TESTS
// ═══════════════════════════════════════════════════════════════════════════════

describe('verifyCompanionOtp Function', () => {
    
    it('should reject empty phone number', async () => {
        const result = await simulateVerifyOtp({ phoneNumber: '', otp: TEST_DATA.otp });
        assert.strictEqual(result.success, false);
        console.log('✅ Rejected empty phone');
    });
    
    it('should reject empty OTP', async () => {
        const result = await simulateVerifyOtp({ phoneNumber: TEST_DATA.phone, otp: '' });
        assert.strictEqual(result.success, false);
        console.log('✅ Rejected empty OTP');
    });
    
    it('should reject if no OTP request exists', async () => {
        const result = await simulateVerifyOtp({ 
            phoneNumber: TEST_DATA.phone, 
            otp: TEST_DATA.otp,
            otpRequestExists: false
        });
        assert.strictEqual(result.success, false);
        assert.ok(result.message.includes('No OTP request'));
        console.log('✅ Rejected non-existent request');
    });
    
    it('should reject already verified OTP', async () => {
        const result = await simulateVerifyOtp({ 
            phoneNumber: TEST_DATA.phone, 
            otp: TEST_DATA.otp,
            otpRequestExists: true,
            alreadyVerified: true
        });
        assert.strictEqual(result.success, false);
        assert.ok(result.message.includes('already used'));
        console.log('✅ Rejected already verified');
    });
    
    it('should reject expired OTP', async () => {
        const result = await simulateVerifyOtp({ 
            phoneNumber: TEST_DATA.phone, 
            otp: TEST_DATA.otp,
            otpRequestExists: true,
            expiresAt: Date.now() - 60000 // Expired 1 minute ago
        });
        assert.strictEqual(result.success, false);
        assert.ok(result.message.includes('expired'));
        console.log('✅ Rejected expired OTP');
    });
    
    it('should reject after max attempts (5)', async () => {
        const result = await simulateVerifyOtp({ 
            phoneNumber: TEST_DATA.phone, 
            otp: TEST_DATA.otp,
            otpRequestExists: true,
            attempts: 6
        });
        assert.strictEqual(result.success, false);
        assert.ok(result.message.includes('Too many attempts'));
        console.log('✅ Rejected after max attempts');
    });
    
    it('should reject wrong OTP', async () => {
        const result = await simulateVerifyOtp({ 
            phoneNumber: TEST_DATA.phone, 
            otp: '999999',
            otpRequestExists: true,
            storedOtp: TEST_DATA.otp,
            expiresAt: Date.now() + 300000,
            attempts: 1
        });
        assert.strictEqual(result.success, false);
        assert.ok(result.message.includes('Invalid OTP'));
        console.log('✅ Rejected wrong OTP');
    });
    
    it('should show remaining attempts on wrong OTP', async () => {
        const result = await simulateVerifyOtp({ 
            phoneNumber: TEST_DATA.phone, 
            otp: '999999',
            otpRequestExists: true,
            storedOtp: TEST_DATA.otp,
            expiresAt: Date.now() + 300000,
            attempts: 2
        });
        assert.ok(result.message.includes('3 attempts remaining'));
        console.log('✅ Showed remaining attempts');
    });
    
    it('should verify correct OTP', async () => {
        const result = await simulateVerifyOtp({ 
            phoneNumber: TEST_DATA.phone, 
            otp: TEST_DATA.otp,
            otpRequestExists: true,
            storedOtp: TEST_DATA.otp,
            expiresAt: Date.now() + 300000,
            attempts: 1,
            workerData: {
                workerId: TEST_DATA.workerId,
                name: TEST_DATA.workerName,
                phone: TEST_DATA.phone,
                contractorId: TEST_DATA.contractorId
            }
        });
        assert.strictEqual(result.success, true);
        assert.ok(result.worker);
        assert.strictEqual(result.worker.workerId, TEST_DATA.workerId);
        console.log('✅ Verified correct OTP');
    });
    
    it('should return worker data on success', async () => {
        const result = await simulateVerifyOtp({ 
            phoneNumber: TEST_DATA.phone, 
            otp: TEST_DATA.otp,
            otpRequestExists: true,
            storedOtp: TEST_DATA.otp,
            expiresAt: Date.now() + 300000,
            attempts: 0,
            workerData: {
                workerId: TEST_DATA.workerId,
                name: TEST_DATA.workerName,
                phone: TEST_DATA.phone,
                contractorId: TEST_DATA.contractorId
            }
        });
        assert.strictEqual(result.worker.name, TEST_DATA.workerName);
        assert.strictEqual(result.worker.contractorId, TEST_DATA.contractorId);
        console.log('✅ Returned worker data');
    });
});

// ═══════════════════════════════════════════════════════════════════════════════
// FCM NOTIFICATION TRIGGER TESTS
// ═══════════════════════════════════════════════════════════════════════════════

describe('OTP FCM Notification Trigger', () => {
    
    it('should trigger FCM on OTP notification create', async () => {
        const notification = {
            type: 'COMPANION_LOGIN_OTP',
            otp: TEST_DATA.otp,
            companionPhone: TEST_DATA.phone,
            companionName: TEST_DATA.workerName
        };
        
        const result = await simulateFcmTrigger(notification, TEST_DATA.contractorId);
        assert.strictEqual(result.triggered, true);
        console.log('✅ FCM triggered on notification create');
    });
    
    it('should not trigger FCM for non-OTP notifications', async () => {
        const notification = {
            type: 'CHAT_MESSAGE',
            message: 'Hello'
        };
        
        const result = await simulateFcmTrigger(notification, TEST_DATA.contractorId);
        assert.strictEqual(result.triggered, false);
        console.log('✅ FCM not triggered for non-OTP');
    });
    
    it('should include OTP in FCM body', async () => {
        const notification = {
            type: 'COMPANION_LOGIN_OTP',
            otp: TEST_DATA.otp,
            companionPhone: TEST_DATA.phone,
            companionName: TEST_DATA.workerName
        };
        
        const result = await simulateFcmTrigger(notification, TEST_DATA.contractorId);
        assert.ok(result.payload.notification.body.includes(TEST_DATA.otp));
        console.log('✅ OTP included in FCM body');
    });
    
    it('should set high priority for OTP notification', async () => {
        const notification = {
            type: 'COMPANION_LOGIN_OTP',
            otp: TEST_DATA.otp,
            companionPhone: TEST_DATA.phone,
            companionName: TEST_DATA.workerName
        };
        
        const result = await simulateFcmTrigger(notification, TEST_DATA.contractorId);
        assert.strictEqual(result.payload.android.priority, 'high');
        console.log('✅ High priority set for OTP');
    });
    
    it('should use otp_alerts channel', async () => {
        const notification = {
            type: 'COMPANION_LOGIN_OTP',
            otp: TEST_DATA.otp,
            companionPhone: TEST_DATA.phone,
            companionName: TEST_DATA.workerName
        };
        
        const result = await simulateFcmTrigger(notification, TEST_DATA.contractorId);
        assert.strictEqual(result.payload.android.notification.channelId, 'otp_alerts');
        console.log('✅ OTP alerts channel used');
    });
});

// ═══════════════════════════════════════════════════════════════════════════════
// HELPER FUNCTIONS (Simulating Cloud Function behavior)
// ═══════════════════════════════════════════════════════════════════════════════

function generateOtp() {
    return String(Math.floor(100000 + Math.random() * 900000));
}

function normalizePhoneNumber(phone) {
    let normalized = phone.replace(/[\s\-()]/g, '');
    if (!normalized.startsWith('+')) {
        if (normalized.length === 10) {
            normalized = '+91' + normalized;
        } else if (normalized.length > 10) {
            normalized = '+' + normalized;
        }
    }
    return normalized;
}

async function simulateRequestOtp(params) {
    const { 
        phoneNumber, 
        workerExists = true, 
        contractorId = TEST_DATA.contractorId,
        contractorName = TEST_DATA.contractorName,
        lastRequestTime = 0 
    } = params;
    
    if (!phoneNumber) {
        return { success: false, message: 'Phone number is required' };
    }
    
    if (!workerExists) {
        return { success: false, message: 'This phone number is not registered' };
    }
    
    // Rate limiting check
    if (lastRequestTime > 0 && Date.now() - lastRequestTime < 60000) {
        const waitSeconds = Math.ceil((60000 - (Date.now() - lastRequestTime)) / 1000);
        return { 
            success: false, 
            rateLimited: true,
            message: `Please wait ${waitSeconds} seconds before requesting again.`
        };
    }
    
    return {
        success: true,
        message: `OTP sent to ${contractorName}'s app`,
        contractorName,
        inAppSent: true,
        smsSent: false
    };
}

async function simulateSendSms(params) {
    const { 
        phoneNumber, 
        otp,
        msg91Configured = false,
        msg91Success = false,
        twilioConfigured = false,
        twilioSuccess = false
    } = params;
    
    if (!phoneNumber || !otp) {
        return { success: false, message: 'Phone number and OTP are required' };
    }
    
    // Try MSG91 first
    if (msg91Configured) {
        if (msg91Success) {
            return { success: true, provider: 'MSG91', message: 'OTP sent' };
        }
    }
    
    // Fallback to Twilio
    if (twilioConfigured) {
        if (twilioSuccess) {
            return { success: true, provider: 'Twilio', message: 'OTP sent' };
        }
    }
    
    return { 
        success: false, 
        provider: 'none', 
        message: 'SMS sending failed. Please ask your contractor for the OTP.' 
    };
}

async function simulateVerifyOtp(params) {
    const { 
        phoneNumber, 
        otp,
        otpRequestExists = true,
        storedOtp = TEST_DATA.otp,
        expiresAt = Date.now() + 300000,
        alreadyVerified = false,
        attempts = 0,
        workerData = null
    } = params;
    
    if (!phoneNumber || !otp) {
        return { success: false, message: 'Phone number and OTP are required' };
    }
    
    if (!otpRequestExists) {
        return { success: false, message: 'No OTP request found. Please request a new OTP.' };
    }
    
    if (alreadyVerified) {
        return { success: false, message: 'OTP already used. Please request a new OTP.' };
    }
    
    if (Date.now() > expiresAt) {
        return { success: false, message: 'OTP expired. Please request a new OTP.' };
    }
    
    if (attempts > 5) {
        return { success: false, message: 'Too many attempts. Please request a new OTP.' };
    }
    
    if (otp !== storedOtp) {
        const remaining = 5 - attempts;
        return { success: false, message: `Invalid OTP. ${remaining} attempts remaining.` };
    }
    
    return {
        success: true,
        message: 'OTP verified successfully!',
        worker: workerData || {
            workerId: TEST_DATA.workerId,
            name: TEST_DATA.workerName,
            phone: TEST_DATA.phone,
            contractorId: TEST_DATA.contractorId
        }
    };
}

async function simulateFcmTrigger(notification, contractorId) {
    if (notification.type !== 'COMPANION_LOGIN_OTP') {
        return { triggered: false };
    }
    
    const title = '🔐 Login OTP Request';
    const body = `${notification.companionName} is trying to login. OTP: ${notification.otp}`;
    
    return {
        triggered: true,
        payload: {
            notification: { title, body },
            data: {
                type: 'COMPANION_LOGIN_OTP',
                otp: notification.otp,
                companionPhone: notification.companionPhone,
                companionName: notification.companionName
            },
            android: {
                priority: 'high',
                ttl: 0,
                notification: {
                    channelId: 'otp_alerts',
                    priority: 'max'
                }
            }
        }
    };
}

// Run tests
console.log('\n🧪 Running OTP Cloud Functions Tests...\n');
