package com.liulichaoxi.earthscore.machine;

import com.liulichaoxi.earthscore.Config;
import com.liulichaoxi.earthscore.drilling.*;
import com.liulichaoxi.earthscore.energy.*;
import com.liulichaoxi.earthscore.geology.*;
import com.liulichaoxi.earthscore.logistics.PipeNetworks;
import com.liulichaoxi.earthscore.materials.*;
import com.liulichaoxi.earthscore.menu.EngineeringMenu;
import com.liulichaoxi.earthscore.registry.*;
import com.liulichaoxi.earthscore.research.*;
import com.liulichaoxi.earthscore.survey.*;

import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.energy.EnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.*;

import java.util.*;

public final class MachineBlockEntity extends BlockEntity implements MenuProvider {
    public static final int ENERGY_CAPACITY = 64000,
            TANK_CAPACITY = 16000,
            DATA_COUNT = ProductionBatch.RESULT + 1;
    private final MachineInventory items = new MachineInventory(this);
    public final ItemStackHandler inventory = items;
    public final IItemHandler automationItems = items.automation;
    final ProcessingCycle process;
    final ProductionBatch batch;
    public final com.liulichaoxi.earthscore.logistics.AutomationPorts ports =
            new com.liulichaoxi.earthscore.logistics.AutomationPorts();
    public final MachineEnergy energy = new MachineEnergy();
    public final FluidTank tank =
            new FluidTank(TANK_CAPACITY, this::acceptsFluid) {
                @Override
                protected void onContentsChanged() {
                    setChanged();
                }
            };
    public final ThermalPlant plant = new ThermalPlant(this);
    public ThermalFieldLedger.Result thermalResult = ThermalFieldLedger.Result.LEGACY;
    public final InstrumentSurvey instrumentSurvey;
    public final com.liulichaoxi.earthscore.telemetry.TelemetryRuntime telemetry;
    public final com.liulichaoxi.earthscore.habitat.HabitatRuntime habitat;
    public final com.liulichaoxi.earthscore.robotics.RoverDockRuntime rover;
    public final com.liulichaoxi.earthscore.logistics.CargoPortRuntime cargo;
    public final com.liulichaoxi.earthscore.logging.WellLoggingRuntime logger;
    public final com.liulichaoxi.earthscore.production.ShaleManifoldRuntime shale;
    public final com.liulichaoxi.earthscore.mining.CoreMinerRuntime miner;

    public int menuSize() {
        return DATA_COUNT;
    }

    public IFluidHandler fluidCapability(Direction side) {
        return plant.capability(side);
    }

    public boolean enabled() {
        return enabled;
    }

    public void setEnabled(boolean value) {
        if (value && batch != null) batch.restartIfComplete();
        enabled = value;
        setChanged();
    }

    public int labTemperature() {
        return labTemperature;
    }

    public int labPressure() {
        return labPressure;
    }

    public void recordGeneration(int amount) {
        generatedLastCycle = amount;
    }

    /** Equipment inputs cannot be siphoned back into outputs by a pipe. */
    public final IFluidHandler automationFluids =
            new PipeNetworks.FluidBuffer() {
                public boolean balancesStorage() {
                    return kind() == MachineKind.DEEP_CARGO_PORT
                            || kind() == MachineKind.PRESSURE_FEEDTHROUGH
                            || kind() == MachineKind.STORAGE_TANK;
                }

                public int protectedAmount() {
                    return kind() == MachineKind.DEEP_CARGO_PORT
                                    && tank.getFluid().getFluid() == Fluids.WATER
                            ? cargo.operatingSupplyTarget()
                            : 0;
                }

                public int pipeFillTarget() {
                    return kind() == MachineKind.HABITAT_CONTROLLER && enabled()
                            ? Math.min(TANK_CAPACITY, 20 * habitat.waterCost())
                            : TANK_CAPACITY;
                }

                public int getTanks() {
                    return 1;
                }

                public FluidStack getFluidInTank(int index) {
                    return tank.getFluid();
                }

                public int getTankCapacity(int index) {
                    return TANK_CAPACITY;
                }

                public boolean isFluidValid(int index, FluidStack fluid) {
                    return acceptsFluid(fluid);
                }

                private boolean input() {
                    return kind() != MachineKind.MUD_PUMP
                            && (!kind().wellhead() || well().mode == WellMode.INJECTION);
                }

                private boolean canDrain() {
                    return kind() == MachineKind.DEEP_CARGO_PORT
                            || kind() == MachineKind.PRESSURE_FEEDTHROUGH
                            || kind() == MachineKind.STORAGE_TANK
                            || kind() == MachineKind.MUD_PUMP
                            || kind().wellhead() && well().mode == WellMode.PRODUCTION;
                }

                public int fill(FluidStack fluid, FluidAction action) {
                    return input() ? tank.fill(fluid, action) : 0;
                }

                private int exportable() {
                    return Math.max(
                            0,
                            tank.getFluidAmount()
                                    - (kind() == MachineKind.DEEP_CARGO_PORT
                                                    && tank.getFluid().getFluid() == Fluids.WATER
                                            ? cargo.operatingSupplyTarget()
                                            : 0));
                }

                public FluidStack drain(FluidStack fluid, FluidAction action) {
                    return canDrain() && !fluid.isEmpty()
                            ? tank.drain(
                                    fluid.copyWithAmount(Math.min(fluid.getAmount(), exportable())),
                                    action)
                            : FluidStack.EMPTY;
                }

                public FluidStack drain(int amount, FluidAction action) {
                    return canDrain() && amount > 0
                            ? tank.drain(Math.min(amount, exportable()), action)
                            : FluidStack.EMPTY;
                }
            };

    private GeologicalColumn cachedColumn;
    int fuelLeft;
    int fuelRemainderFE;
    String fuelOrigin = "";
    boolean enabled = true;
    boolean autoSupport;

    public boolean automaticSupport() {
        return enabled && autoSupport;
    }

    int generatedLastCycle;
    private long pumpjackWorkUntil;

    /** A paid oil-lift step drives the visual stroke for one operating interval. */
    public void recordPumpjackWork() {
        pumpjackWorkUntil = level.getGameTime() + 20;
        if (!getBlockState().getValue(MachineBlock.ACTIVE))
            level.setBlock(
                    worldPosition,
                    getBlockState().setValue(MachineBlock.ACTIVE, true),
                    Block.UPDATE_CLIENTS);
    }

    int realmTarget = 1;
    int lubricationLeft;
    int archiveIndex = -1, labTemperature = 1500, labPressure = 24000;

    public void setRealmTarget(int target) {
        realmTarget = Math.clamp(target, 0, 4);
        setChanged();
    }

    private Borehole clientPlaceholder;
    // Transient render evidence of a successful transfer, never a second fluid inventory.
    public int pipeFlowColor;
    public long pipeFlowUntil;
    long coolingWorkUntil;

    public void showPipeTransfer(FluidStack fluid) {
        if (level == null || level.isClientSide || kind() != MachineKind.FLUID_PIPE) return;
        int id = ModFluids.kindId(fluid.getFluid());
        pipeFlowColor =
                switch (id) {
                    case 1 -> 0x493b29;
                    case 2 -> 0xb0c4ac;
                    case 3 -> 0xcb9962;
                    case 5 -> 0x688b86;
                    case 6 -> 0xb2b99a;
                    default -> 0x428bb4;
                };
        pipeFlowUntil = level.getGameTime() + 25;
        level.sendBlockUpdated(
                worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider lookup) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("pipeFlowColor", pipeFlowColor);
        tag.putLong("pipeFlowUntil", pipeFlowUntil);
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider lookup) {
        pipeFlowColor = tag.getInt("pipeFlowColor");
        pipeFlowUntil = tag.getLong("pipeFlowUntil");
    }

    @Override
    public net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onDataPacket(
            net.minecraft.network.Connection connection,
            net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket packet,
            HolderLookup.Provider lookup) {
        handleUpdateTag(packet.getTag(), lookup);
    }

    public MachineBlockEntity(BlockPos pos, BlockState state) {
        super(ModContent.MACHINE_ENTITY.get(), pos, state);
        MachineKind k = kind();
        process = k.recipeMachine() ? new ProcessingCycle() : null;
        batch = k.batchMachine() ? new ProductionBatch() : null;
        instrumentSurvey = k.surveyInstrument() ? new InstrumentSurvey(this) : null;
        telemetry =
                k.telemetry()
                        ? new com.liulichaoxi.earthscore.telemetry.TelemetryRuntime(this)
                        : null;
        habitat =
                k == MachineKind.HABITAT_CONTROLLER
                        ? new com.liulichaoxi.earthscore.habitat.HabitatRuntime(this)
                        : null;
        cargo =
                k == MachineKind.DEEP_CARGO_PORT
                        ? new com.liulichaoxi.earthscore.logistics.CargoPortRuntime(this)
                        : null;
        rover =
                k == MachineKind.ROVER_DOCK
                        ? new com.liulichaoxi.earthscore.robotics.RoverDockRuntime(this)
                        : null;
        logger =
                k == MachineKind.WELL_LOGGER
                        ? new com.liulichaoxi.earthscore.logging.WellLoggingRuntime(
                                this, ModContent.WELL_LOG_REPORT::get)
                        : null;
        shale =
                k == MachineKind.COMPLETION_MANIFOLD
                        ? new com.liulichaoxi.earthscore.production.ShaleManifoldRuntime(this)
                        : null;
        miner =
                k == MachineKind.CORE_MINER
                        ? new com.liulichaoxi.earthscore.mining.CoreMinerRuntime(this)
                        : null;
    }

    public MachineKind kind() {
        return ((MachineBlock) getBlockState().getBlock()).kind();
    }

    public ServerLevel serverLevel() {
        return (ServerLevel) Objects.requireNonNull(level);
    }

    public GeologySavedData data() {
        return GeologySavedData.get(serverLevel());
    }

    int publicDrillingLimit() {
        var technology = DrillingTechnology.of(inventory.getStackInSlot(0));
        return technology.tier() == 1 ? 0 : technology.depthLimit(column());
    }

    public GeologicalColumn column() {
        if (cachedColumn == null)
            cachedColumn =
                    data().column(
                                    serverLevel().getSeed(),
                                    worldPosition.getX(),
                                    worldPosition.getZ());
        return cachedColumn;
    }

    public Borehole well() {
        if (level instanceof ServerLevel)
            return data().well(worldPosition.getX(), worldPosition.getZ());
        if (clientPlaceholder == null) clientPlaceholder = new Borehole();
        return clientPlaceholder;
    }

    public Optional<Reservoir> tappedReservoir() {
        return column().reservoir()
                .filter(r -> r.contains(well().depth))
                .or(
                        () ->
                                data().artificialAt(
                                                worldPosition.getX(),
                                                worldPosition.getZ(),
                                                well().depth));
    }

    private boolean acceptsFluid(FluidStack f) {
        return switch (kind()) {
            case WELLHEAD ->
                    level instanceof ServerLevel && well().mode == WellMode.INJECTION
                            ? f.getFluid() == Fluids.WATER
                            : ModFluids.kindId(f.getFluid()) > 0;
            case PRODUCTION_WELLHEAD -> ModFluids.kindId(f.getFluid()) > 0;
            case INJECTION_WELLHEAD -> f.getFluid() == Fluids.WATER;
            case MUD_PUMP,
                            COOLING_UNIT,
                            ACTIVE_COOLER,
                            PROBE_LAUNCHER,
                            MISSION_CONTROL,
                            DEEP_RELAY,
                            DEEP_OBSERVATORY,
                            HABITAT_CONTROLLER,
                            PRESSURE_FEEDTHROUGH,
                            ROVER_DOCK,
                            DEEP_CARGO_PORT,
                            WELL_LOGGER,
                            CORE_MINER ->
                    f.getFluid() == Fluids.WATER;
            case FUEL_GENERATOR, TURBINE_GENERATOR ->
                    f.getFluid() == ModFluids.fluid(FluidKind.OIL)
                            || f.getFluid() == ModFluids.fluid(FluidKind.NATURAL_GAS);
            case GEOTHERMAL_GENERATOR -> f.getFluid() == ModFluids.fluid(FluidKind.HOT_WATER);
            case STORAGE_TANK -> !f.isEmpty();
            case GAS_SEPARATOR, HEAT_EXCHANGER, STEAM_TURBINE, COOLING_TOWER, COMPLETION_MANIFOLD ->
                    plant.accepts(0, f);
            case STIMULATION_PUMP -> f.getFluid() == Fluids.WATER;
            default -> false;
        };
    }

    public static void tick(
            Level level, BlockPos pos, BlockState state, MachineBlockEntity machine) {
        if (level.getGameTime() % 20 == 0) machine.runCycle();
    }

    public void runCycle() {
        if (!(level instanceof ServerLevel)) return;
        generatedLastCycle = 0;
        if (kind().thermalPlant()) plant.resetCycle();
        switch (kind()) {
            case FUEL_GENERATOR, TURBINE_GENERATOR -> generateFuel();
            case MUD_PUMP -> pumpWater();
            case WELLHEAD, PRODUCTION_WELLHEAD, INJECTION_WELLHEAD -> {
                ensureWellMode();
                WellOperations.operateWell(this);
            }
            case HEAT_EXCHANGER, STEAM_TURBINE, COOLING_TOWER -> plant.run();
            case GEOTHERMAL_GENERATOR -> GeothermalGeneration.generateGeothermal(this);
            case FE_CABLE, FLUID_PIPE, ITEM_PIPE -> PipeNetworks.transfer(this);
            case LIFE_SUPPORT_STATION -> makeOxygen();
            case ELECTRIC_FURNACE -> ProcessingOperations.smelt(this);
            case REFINERY, ALLOY_FURNACE, METAL_WORKER, HPHT_PRESS ->
                    ProcessingOperations.processRecipe(this);
            case CORE_ANALYZER -> ProcessingOperations.analyzeCore(this);
            case CORE_MINER -> miner.tick();
            case GRAVIMETER, MAGNETOMETER, ELECTROMAGNETIC_SURVEYOR -> instrumentSurvey.tick();
            case PROBE_LAUNCHER, MISSION_CONTROL, DEEP_RELAY, DEEP_OBSERVATORY -> telemetry.tick();
            case HABITAT_CONTROLLER -> {
                habitat.tick();
                telemetry.residencyTick();
            }
            case ROVER_DOCK -> {
                telemetry.tick();
                rover.tick();
            }
            case DEEP_CARGO_PORT -> {
                telemetry.tick();
                cargo.tick();
            }
            case WELL_LOGGER -> logger.tick();
            case COMPLETION_MANIFOLD -> shale.tick();
            case GAS_SEPARATOR -> separateGas();
            default -> {}
        }
        boolean lit =
                switch (kind()) {
                    case WELLHEAD, PRODUCTION_WELLHEAD, INJECTION_WELLHEAD -> well().active;
                    case PUMPJACK -> enabled && level.getGameTime() < pumpjackWorkUntil;
                    case COOLING_UNIT -> enabled && level.getGameTime() < coolingWorkUntil;
                    case DRILL_CONTROLLER -> automaticSupport();
                    case BATTERY -> energy.getEnergyStored() > 0;
                    default -> generatedLastCycle > 0 || kind().thermalPlant() && plant.state == 5;
                };
        if (getBlockState().getValue(MachineBlock.ACTIVE) != lit)
            level.setBlock(
                    worldPosition,
                    getBlockState().setValue(MachineBlock.ACTIVE, lit),
                    Block.UPDATE_CLIENTS);
        if (kind().wellhead()) {
            well().recordStatus(level.getGameTime());
            data().setDirty();
        }
        if (!kind().conduit()
                && kind() != MachineKind.STORAGE_TANK
                && kind() != MachineKind.BATTERY
                && kind() != MachineKind.PRESSURE_FEEDTHROUGH) setChanged();
    }

    public static boolean isBit(ItemStack stack) {
        return stack.is(ModContent.DRILL_BIT)
                || stack.is(ModContent.CARBIDE_BIT)
                || stack.is(ModContent.REINFORCED_BIT)
                || stack.is(ModContent.THERMAL_BIT)
                || stack.is(ModContent.PLASMA_BIT)
                || stack.is(ModContent.ELECTROMAGNETIC_PROBE);
    }

    public static boolean isCasing(ItemStack stack) {
        return CasingGrade.of(stack) != null;
    }

    public static int powerCost(int base) {
        return Math.clamp((int) Math.ceil(base * Config.FE_MULTIPLIER.get()), 1, 64000);
    }

    private void separateGas() {
        if (tank.getFluid().getFluid() == ModFluids.fluid(FluidKind.WELL_FLUID)) {
            plant.run();
            return;
        }
        if (!enabled
                || energy.getEnergyStored() < powerCost(100)
                || tank.getFluidAmount() < 1000
                || !inventory.getStackInSlot(0).is(ModContent.EMPTY_CAN)) return;
        var result =
                new ItemStack(
                        tank.getFluid().getFluid() == ModFluids.fluid(FluidKind.NATURAL_GAS)
                                ? ModContent.GAS_CAN.get()
                                : ModContent.OIL_CAN.get());
        if (!canAcceptOutputs(result)) return;
        tank.drain(1000, FluidAction.EXECUTE);
        energy.consume(powerCost(100));
        inventory.extractItem(0, 1, false);
        addOutput(result);
        generatedLastCycle = 1;
        plant.state = 5;
        plant.processed = 1000;
    }

    boolean arraySurvey(Player player) {
        if (!enabled || energy.getEnergyStored() < powerCost(2000)) return false;
        var source =
                nearby(MachineKind.SEISMIC_SOURCE, 8)
                        .filter(m -> m.enabled && m.energy.getEnergyStored() >= powerCost(1000));
        var receivers =
                nearbyAll(MachineKind.SEISMOMETER, 8).stream()
                        .filter(m -> m.enabled && m.energy.getEnergyStored() >= powerCost(100))
                        .limit(8)
                        .toList();
        if (source.isEmpty() || receivers.size() < 2) {
            player.displayClientMessage(
                    Component.translatable("message.earths_core.array_required"), true);
            return false;
        }
        long directions =
                receivers.stream()
                        .map(
                                m ->
                                        Direction.getNearest(
                                                m.worldPosition.getX() - worldPosition.getX(),
                                                0,
                                                m.worldPosition.getZ() - worldPosition.getZ()))
                        .distinct()
                        .count();
        int confidence =
                Math.clamp(
                        (int)
                                ((45
                                                + receivers.size() * 4
                                                + directions * 3
                                                - column().cell().fracture() * 10)
                                        * Config.SURVEY_ACCURACY.get()),
                        42,
                        90);
        energy.consume(powerCost(2000));
        source.get().energy.consume(powerCost(1000));
        receivers.forEach(m -> m.energy.consume(powerCost(100)));
        data().observe(
                        worldPosition.getX(),
                        worldPosition.getZ(),
                        SurveyObservation.measure(
                                column(), receivers.size(), confidence, level.getGameTime()));
        data().research("seismic_array");
        data().recordEvidence(
                        SurveyEvidence.seismic(
                                column(),
                                kind().id(),
                                worldPosition,
                                confidence,
                                level.getGameTime()));
        player.displayClientMessage(
                Component.translatable("message.earths_core.array_complete", confidence), false);
        setChanged();
        return true;
    }

    private void makeOxygen() {
        if (!enabled
                || !level.dimension().equals(Level.OVERWORLD)
                || energy.getEnergyStored() < powerCost(200)
                || !inventory.getStackInSlot(0).is(ModContent.EMPTY_CAN)) return;
        ItemStack cell = new ItemStack(ModContent.DEEP_MATERIALS.get("oxygen_cell").get());
        if (!canAcceptOutputs(cell)) return;
        inventory.extractItem(0, 1, false);
        energy.consume(powerCost(200));
        addOutput(cell);
        generatedLastCycle = 1;
    }

    private void generateFuel() {
        int output = CombustionFuel.output(kind());
        int next = fuelLeft > 0 || fuelRemainderFE == 0 ? output : fuelRemainderFE;
        if (!enabled || energy.getEnergyStored() > ENERGY_CAPACITY - next) return;
        if (fuelLeft <= 0 && fuelRemainderFE == 0) {
            ItemStack fuel = inventory.getStackInSlot(0);
            long budget = CombustionFuel.itemEnergy(fuel, kind());
            if (budget > 0) {
                ItemStack remainder = fuel.getCraftingRemainingItem();
                if (fuel.is(ModContent.OIL_CAN) || fuel.is(ModContent.GAS_CAN))
                    remainder = new ItemStack(ModContent.EMPTY_CAN.get());
                if (!remainder.isEmpty() && !canAcceptOutputs(remainder)) return;
                fuelOrigin =
                        fuel.is(ModContent.OIL_CAN)
                                ? "OIL"
                                : fuel.is(ModContent.GAS_CAN) ? "NATURAL_GAS" : "";
                fuelLeft = (int) (budget / output);
                fuelRemainderFE = (int) (budget % output);
                inventory.extractItem(0, 1, false);
                if (!remainder.isEmpty()) addOutput(remainder);
            } else if (!tank.isEmpty()) {
                int amount = Math.min(CombustionFuel.batch(kind()), tank.getFluidAmount());
                var fluid =
                        tank.getFluid().getFluid() == ModFluids.fluid(FluidKind.OIL)
                                ? FluidKind.OIL
                                : tank.getFluid().getFluid()
                                                == ModFluids.fluid(FluidKind.NATURAL_GAS)
                                        ? FluidKind.NATURAL_GAS
                                        : null;
                if (fluid == null) return;
                budget = CombustionFuel.fluidEnergy(fluid, amount, kind());
                fuelOrigin = fluid.name();
                tank.drain(amount, FluidAction.EXECUTE);
                fuelLeft = (int) (budget / output);
                fuelRemainderFE = (int) (budget % output);
            }
        }
        int generated = fuelLeft > 0 ? output : fuelRemainderFE;
        if (generated > 0) {
            if (fuelLeft > 0) fuelLeft--;
            else fuelRemainderFE = 0;
            energy.add(generated);
            generatedLastCycle = generated;
            if (!fuelOrigin.isEmpty())
                com.liulichaoxi.earthscore.research.EngineeringWorkData.get(serverLevel())
                        .generation(this, fuelOrigin, generated);
        }
    }

    private void pumpWater() {
        if (!enabled || tank.getSpace() < 1000 || energy.getEnergyStored() < powerCost(80)) return;
        boolean source = hasWaterSource();
        if (source) {
            tank.fill(new FluidStack(Fluids.WATER, 1000), FluidAction.EXECUTE);
            energy.consume(powerCost(80));
            generatedLastCycle = 1;
        }
    }

    boolean hasWaterSource() {
        return Arrays.stream(Direction.values())
                .anyMatch(
                        d ->
                                level.isLoaded(worldPosition.relative(d))
                                        && level.getFluidState(worldPosition.relative(d)).isSource()
                                        && level.getFluidState(worldPosition.relative(d)).getType()
                                                == Fluids.WATER);
    }

    public boolean validRig() {
        return RigBlueprints.valid(this);
    }

    void ensureWellMode() {
        if (kind() == MachineKind.PRODUCTION_WELLHEAD) well().mode = WellMode.PRODUCTION;
        else if (kind() == MachineKind.INJECTION_WELLHEAD) well().mode = WellMode.INJECTION;
    }

    public Optional<MachineBlockEntity> nearby(MachineKind target, int radius) {
        return MachineNeighbors.nearest(this, target, radius);
    }

    public List<MachineBlockEntity> nearbyWells(int radius) {
        return MachineNeighbors.wells(this, radius);
    }

    public List<MachineBlockEntity> nearbyAll(MachineKind target, int radius) {
        return MachineNeighbors.all(this, target, radius);
    }

    boolean hasBlockNearby(Block block, int radius) {
        for (BlockPos p :
                BlockPos.betweenClosed(
                        worldPosition.offset(-radius, -1, -radius),
                        worldPosition.offset(radius, 1, radius)))
            if (level.isLoaded(p) && level.getBlockState(p).is(block)) return true;
        return false;
    }

    public MachineBlockEntity menuTarget() {
        return kind() == MachineKind.ENGINEERING_CONSOLE
                ? nearbyWells(8).stream().findFirst().orElse(this)
                : this;
    }

    public boolean handleButton(Player player, int id) {
        return MachineActions.handle(this, player, id);
    }

    public boolean canAcceptOutputs(ItemStack... stacks) {
        return items.canFit(stacks);
    }

    public void addOutput(ItemStack stack) {
        items.insertOutput(stack);
    }

    public void finishBatchCycle() {
        if (batch.recordCompletion()) setEnabled(false);
    }

    public boolean interactWithCan(Player player, InteractionHand hand) {
        return interactWithCan(player, hand, null);
    }

    public boolean interactWithCan(Player player, InteractionHand hand, Direction side) {
        ItemStack held = player.getItemInHand(hand);
        boolean applicable =
                held.is(ModContent.EMPTY_CAN)
                        || held.is(ModContent.OIL_CAN)
                        || held.is(ModContent.GAS_CAN)
                        || held.is(ModContent.HOT_WATER_CAN)
                        || held.is(ModContent.FORMATION_WATER_CAN)
                        || held.is(ModContent.BRINE_CAN)
                        || held.is(Items.WATER_BUCKET);
        if (!applicable) return false;
        if (level.isClientSide) return true;
        ItemStack result;
        IFluidHandler access =
                kind().thermalPlant()
                                || kind() == MachineKind.PRODUCTION_WELLHEAD
                                || kind() == MachineKind.INJECTION_WELLHEAD
                                || kind() == MachineKind.COMPLETION_MANIFOLD
                        ? fluidCapability(side)
                        : tank;
        if (access == null) return false;
        if (held.is(ModContent.EMPTY_CAN)) {
            var fluid = access.drain(1000, FluidAction.SIMULATE);
            if (fluid.getAmount() < 1000) return false;
            int kind = ModFluids.kindId(fluid.getFluid());
            var can =
                    switch (kind) {
                        case 1 -> ModContent.OIL_CAN;
                        case 2 -> ModContent.GAS_CAN;
                        case 3 -> ModContent.HOT_WATER_CAN;
                        case 5 -> ModContent.FORMATION_WATER_CAN;
                        case 6 -> ModContent.BRINE_CAN;
                        default -> null;
                    };
            if (can == null) return false;
            result = new ItemStack(can.get());
            ThermalFluids.preserveInCan(fluid, result);
            access.drain(1000, FluidAction.EXECUTE);
        } else {
            net.minecraft.world.level.material.Fluid fluid =
                    held.is(Items.WATER_BUCKET)
                            ? Fluids.WATER
                            : ModFluids.fluid(
                                    held.is(ModContent.OIL_CAN)
                                            ? FluidKind.OIL
                                            : held.is(ModContent.GAS_CAN)
                                                    ? FluidKind.NATURAL_GAS
                                                    : held.is(ModContent.FORMATION_WATER_CAN)
                                                            ? FluidKind.FORMATION_WATER
                                                            : held.is(ModContent.BRINE_CAN)
                                                                    ? FluidKind.BRINE
                                                                    : FluidKind.HOT_WATER);
            FluidStack stack = new FluidStack(fluid, 1000);
            ThermalFluids.restoreFromCan(held, stack);
            if (access.fill(stack, FluidAction.SIMULATE) != 1000) return false;
            access.fill(stack, FluidAction.EXECUTE);
            result =
                    new ItemStack(
                            held.is(Items.WATER_BUCKET)
                                    ? Items.BUCKET
                                    : ModContent.EMPTY_CAN.get());
        }
        held.shrink(1);
        if (held.isEmpty()) player.setItemInHand(hand, result);
        else if (!player.getInventory().add(result)) player.drop(result, false);
        setChanged();
        return true;
    }

    public void dropContents() {
        if (kind() == MachineKind.WELL_LOGGER && level instanceof ServerLevel) logger.removed();
        for (int slot = 0; slot < inventory.getSlots(); slot++)
            Containers.dropItemStack(
                    level,
                    worldPosition.getX(),
                    worldPosition.getY(),
                    worldPosition.getZ(),
                    inventory.getStackInSlot(slot));
        if (kind().wellhead() && level instanceof ServerLevel) {
            well().active = false;
            data().setDirty();
        }
        if (kind().telemetry() && level instanceof ServerLevel)
            telemetry.data().removeNode(telemetry.node);
        if (kind().telemetry() && level instanceof ServerLevel)
            com.liulichaoxi.earthscore.telemetry.RelayResidency.release(this);
        if (kind() == MachineKind.HABITAT_CONTROLLER && level instanceof ServerLevel)
            com.liulichaoxi.earthscore.habitat.HabitatNetwork.remove(this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.saveAdditional(tag, lookup);
        MachineStorage.save(this, tag, lookup);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.loadAdditional(tag, lookup);
        MachineStorage.load(this, tag, lookup);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.earths_core." + kind().id());
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory playerInventory, Player player) {
        return new EngineeringMenu(id, playerInventory, this);
    }

    public ContainerData menuData() {
        return new MachineMenuData(this);
    }

    public final class MachineEnergy extends EnergyStorage {
        private MachineEnergy() {
            super(ENERGY_CAPACITY, 16000, 16000);
        }

        @Override
        public boolean canReceive() {
            return kind().energySink();
        }

        @Override
        public boolean canExtract() {
            return kind().energySource();
        }

        @Override
        public int receiveEnergy(int amount, boolean simulate) {
            int n = super.receiveEnergy(amount, simulate);
            if (!simulate && n > 0) setChanged();
            return n;
        }

        @Override
        public int extractEnergy(int amount, boolean simulate) {
            int n = super.extractEnergy(amount, simulate);
            if (!simulate && n > 0) setChanged();
            return n;
        }

        public void add(int amount) {
            set(energy + amount);
        }

        public void consume(int amount) {
            set(energy - amount);
        }

        public void set(int amount) {
            energy = Math.clamp(amount, 0, capacity);
            setChanged();
        }
    }
}
