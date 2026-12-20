package dev.harmony.client.core;

import dev.harmony.client.core.module.ModuleManager;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ModuleManagerTest {
    @Test
    void registersUniqueModulesAndClosesRegistration() {
        ModuleManager manager = new ModuleManager();
        TestModule module = manager.register(new TestModule());
        assertSame(module, manager.find("test_module"));
        assertThrows(IllegalArgumentException.class, () -> manager.register(new TestModule()));
        manager.completeRegistration();
        assertThrows(IllegalStateException.class, () -> manager.register(new TestModule()));
        assertThrows(IllegalStateException.class, () -> manager.setEnabled(new TestModule(), true));
    }

    @Test
    void managesSubscriptionsAcrossRepeatedTransitionsAndShutdown() {
        ModuleManager manager = new ModuleManager();
        TestModule module = manager.register(new TestModule());
        module.event.publish(100);
        manager.setEnabled(module, true);
        manager.setEnabled(module, true);
        module.event.publish(1);
        manager.setEnabled(module, false);
        module.event.publish(100);
        manager.setEnabled(module, true);
        module.event.publish(2);
        manager.shutdown();
        manager.shutdown();
        module.event.publish(100);
        assertEquals(2, module.enableCount);
        assertEquals(2, module.disableCount);
        assertEquals(3, module.received);
        assertFalse(module.isEnabled());
    }

    @Test
    void cleansUpSubscriptionsAfterFailedEnableAndAllowsRetry() {
        ModuleManager manager = new ModuleManager();
        TestModule module = manager.register(new TestModule());
        module.failEnable = true;
        manager.setEnabled(module, true);
        module.event.publish(100);
        assertFalse(module.isEnabled());
        assertEquals(0, module.received);
        assertEquals(1, module.disableCount);

        module.failEnable = false;
        manager.setEnabled(module, true);
        module.event.publish(1);
        assertEquals(1, module.received);
        manager.shutdown();
    }
}
