package com.example.tobacco.schedule;

import com.google.ortools.Loader;
import com.google.ortools.sat.CpModel;
import com.google.ortools.sat.CpSolver;
import com.google.ortools.sat.CpSolverStatus;
import com.google.ortools.sat.IntVar;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

class OrToolsNativeSmokeTest {

    @Test
    void shouldRunCpSatOnThisMachine() {
        Loader.loadNativeLibraries();

        CpModel model = new CpModel();
        IntVar x = model.newIntVar(0, 10, "x");
        IntVar y = model.newIntVar(0, 10, "y");

        model.addEquality(com.google.ortools.sat.LinearExpr.sum(new IntVar[]{x, y}), 7);
        model.minimize(x);

        CpSolver solver = new CpSolver();
        solver.getParameters().setNumSearchWorkers(1);

        CpSolverStatus status = solver.solve(model);

        assertTrue(
                status == CpSolverStatus.OPTIMAL || status == CpSolverStatus.FEASIBLE,
                "OR-Tools CP-SAT native runtime is not working, status=" + status
        );
    }
}
